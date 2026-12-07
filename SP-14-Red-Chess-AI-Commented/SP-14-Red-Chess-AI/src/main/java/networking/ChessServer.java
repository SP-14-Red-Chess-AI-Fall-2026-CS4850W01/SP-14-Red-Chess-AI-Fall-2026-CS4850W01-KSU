package networking;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;
import java.net.InetSocketAddress;
import java.util.Map;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Authoritative chess server. Clients never decide anything: they send CREATE_GAME, JOIN_GAME and
 * MOVE requests, and this class checks each one against ChessLib's rules and answers with the
 * resulting state. Each room's board lives in GameManager; this class owns the networking,
 * validation and notifications.
 * The WebSocket library calls the handlers below from its own worker threads,
 * possibly at the same time for different connections. Shared maps are therefore thread-safe
 * (ConcurrentHashMap here, synchronized methods in GameManager), and processMove is synchronized
 * so two moves can never modify the same board at once.
 */
public class ChessServer extends WebSocketServer {
    //Owns every room and the player-to-room lookup.
    private final GameManager gameManager = new GameManager();
    // Converts between JSON text and GameMessage objects. Unknown JSON fields are ignored
    // instead of causing an error, so newer clients can add fields without breaking the server.
    private final ObjectMapper mapper = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    //Which color each connected player holds ("WHITE" or "BLACK"). Used to check turns.
    private final Map<WebSocket, String> playerColors = new ConcurrentHashMap<>();

    /** Prepares a server on the given port; it does not listen until start() is called. */
    public ChessServer(int port) {
        super(new InetSocketAddress(port));
    }


    /** A new client connected. The client is not in any game until it sends CREATE_GAME or JOIN_GAME. */
    @Override
    public void onOpen(WebSocket connection, ClientHandshake handshake) {
        System.out.println("Player connected: " + connection);
    }

    /** Parses one JSON request from a client and routes it by its type field. */
    @Override
    public void onMessage(WebSocket connection, String message) {
        try {
            GameMessage received = mapper.readValue(message, GameMessage.class);
            switch (received.type) {
                case "CREATE_GAME":
                    createGame(connection);
                    break;
                case "JOIN_GAME":
                    joinGame(connection, received.gameId);
                    break;
                case "MOVE":
                    processMove(connection, received);
                    break;
                default:
                    sendError(connection, "Unknown message type.");
            }
        } catch (Exception e) {
            // Bad JSON or a missing type: tell the sender and keep the connection open.
            sendError(connection, "Invalid message.");
            e.printStackTrace();
        }
    }

    /** Creates a room for this player, who becomes White, and replies with the game ID. */
    private void createGame(WebSocket player) {
        GameManager.GameRoom game = gameManager.createGame(player);
        //Null means this connection is already in a room; a player can only be in one.
        if (game == null) {
            sendError(player, "You are already in a game.");
            return;
        }
        playerColors.put(player, "WHITE");
        GameMessage response = new GameMessage("GAME_CREATED");
        response.gameId = game.gameId;
        response.color = "WHITE";
        response.fen = game.board.getFen();
        sendMessage(player, response);
        System.out.println("Game created: " + game.gameId);
    }

    /** Puts this player into an existing room as Black and tells both players. */
    private void joinGame(WebSocket player, String gameId) {
        if (gameId == null) {
            sendError(player, "Missing game ID.");
            return;
        }
        GameManager.GameRoom game = gameManager.joinGame(gameId, player);
        if (game == null) {
            sendError(player, "Game does not exist or is full.");
            return;
        }
        playerColors.put(player, "BLACK");
        // Tell the joiner their color and the starting position...
        GameMessage joined = new GameMessage("GAME_JOINED");
        joined.gameId = game.gameId;
        joined.color = "BLACK";
        joined.fen = game.board.getFen();
        sendMessage(player, joined);
        // ...and tell the host that the opponent has arrived, so White can start moving.
        GameMessage notification = new GameMessage("PLAYER_JOINED");
        notification.gameId = game.gameId;
        sendMessage(game.whitePlayer, notification);
        System.out.println("Player joined game: " + game.gameId);
    }

    /**
     * Validates and applies one move, then sends the new position to both players. Every
     * check below rejects the request with an ERROR message and leaves the board unchanged.
     * Synchronized so concurrent moves cannot touch the same board at the same time.
     */
    private synchronized void processMove(WebSocket player, GameMessage message) {
        //The room must exist, and the sender must be one of its two players.
        GameManager.GameRoom game = gameManager.getGame(message.gameId);
        if (game == null) {
            sendError(player, "Game not found.");
            return;
        }
        String color = playerColors.get(player);
        if (color == null || (!player.equals(game.whitePlayer) && !player.equals(game.blackPlayer))) {
            sendError(player, "You are not part of this game.");
            return;
        }
        // Moves are only allowed once both players are in the room.
        if (game.blackPlayer == null) {
            sendError(player, "Waiting for an opponent to join.");
            return;
        }
        Board board = game.board;
        //Verify if it is this player's turn.
        String currentTurn = board.getSideToMove().toString();
        if (!color.equals(currentTurn)) {
            sendError(player, "It is not your turn.");
            return;
        }
        if (game.board.isMated() || game.board.isDraw()) {
            sendError(player, "This game has already ended.");
            return;
        }
        try {
            //Rebuild the move from the client's coordinates (for example "e7" + "e8" + "q").
            //Construct a UCI move.
            String uci = message.from + message.to;
            if (message.promotion != null) {
                uci += message.promotion.toLowerCase();
            }
            Move move = new Move(uci, board.getSideToMove());
            if (!board.legalMoves().contains(move)) {
                sendError(player, "Illegal chess move.");
                return;
            }
            //Apply the validated move.
            board.doMove(move);
            game.lastActivity = java.time.Instant.now();
            //Send the result to BOTH players, including the one who moved. The FEN is the authoritative position; from/to/promotion let clients show the move.
            //Broadcast the authoritative board position.
            GameMessage update = new GameMessage("GAME_STATE");
            update.gameId = game.gameId;
            update.fen = board.getFen();
            update.from = message.from;
            update.to = message.to;
            update.promotion = message.promotion;
            sendMessage(game.whitePlayer, update);
            sendMessage(game.blackPlayer, update);
            System.out.println(
                    "Move played in " + game.gameId + ": " + uci);
        } catch (Exception e) {
            // Malformed squares in the request (for example "z9") end up here.
            sendError(player, "Could not process move.");
            e.printStackTrace();
        }
    }

    /** Sends an ERROR message with a readable reason to one player. */
    private void sendError(WebSocket player, String error) {
        GameMessage response = new GameMessage("ERROR");
        response.message = error;
        sendMessage(player, response);
    }

    /** Serializes a message to JSON and sends it; silently skips players who are gone. */
    private void sendMessage(WebSocket player, GameMessage message) {
        // A null or closed connection is normal (for example a player who just disconnected).
        if (player == null || !player.isOpen()) {
            return;
        }
        try {
            String json = mapper.writeValueAsString(message);
            player.send(json);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Background timer that removes rooms nobody joined. A daemon thread does not keep the JVM
     * alive after the server stops.
     */
    private final ScheduledExecutorService cleanupScheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "chess-room-cleanup");
                thread.setDaemon(true);
                return thread;
            });


    /**
     * A client disconnected (closed the app, lost wifi, or left on purpose). The whole room is
     * deleted, since the game cannot continue with one player, and the opponent is notified.
     */
    @Override
    public void onClose(WebSocket connection, int code, String reason, boolean remote) {
        String color = playerColors.remove(connection);
        // Remove the disconnected player and their entire game.
        GameManager.GameRoom game = gameManager.removePlayer(connection);
        System.out.println("Player disconnected.");
        // No room means they were never in a game, so nobody else needs to be told.
        if (game == null) {
            return;
        }
        // Identify the remaining player.
        WebSocket opponent;
        if (connection.equals(game.whitePlayer)) {
            opponent = game.blackPlayer;
            if (color == null) {
                color = "WHITE";
            }
        } else {
            opponent = game.whitePlayer;
            if (color == null) {
                color = "BLACK";
            }
        }
        if (opponent != null) {
            // Remove the opponent's old game assignment.
            playerColors.remove(opponent);
            if (opponent.isOpen()) {
                // Note: the color in this message is the color of the player who LEFT.
                GameMessage notification = new GameMessage("PLAYER_DISCONNECTED");
                notification.gameId = game.gameId;
                notification.color = color;
                notification.message = "Your opponent disconnected.";
                sendMessage(opponent, notification);
            }
        }
        System.out.println(
                "Game room removed: " + game.gameId);
    }

    /** Runs every minute: deletes rooms that waited too long for a second player. */
    private void cleanupExpiredRooms() {
        // An uncaught exception would silently cancel every future scheduled run.
        try {
            // Remove rooms waiting longer than five minutes.
            var expiredRooms = gameManager.cleanupExpiredRooms(Duration.ofMinutes(5));
            for (GameManager.GameRoom game : expiredRooms) {
                playerColors.remove(game.whitePlayer);
                // Only the host is in an expired room, so only the host is notified.
                GameMessage notification = new GameMessage("ROOM_EXPIRED");
                notification.gameId = game.gameId;
                notification.message = "Game room expired because nobody joined.";
                sendMessage(game.whitePlayer, notification);
                System.out.println("Expired game room removed: " + game.gameId);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    /** Called for connection or server errors; only logged. */
    @Override
    public void onError(WebSocket connection, Exception error) {
        error.printStackTrace();
    }

    /** Called once the server is listening; starts the periodic room cleanup. */
    @Override
    public void onStart() {
        System.out.println("Chess server started!");
        // Check for expired rooms every minute.
        cleanupScheduler.scheduleAtFixedRate(this::cleanupExpiredRooms, 1, 1, TimeUnit.MINUTES);
    }
}