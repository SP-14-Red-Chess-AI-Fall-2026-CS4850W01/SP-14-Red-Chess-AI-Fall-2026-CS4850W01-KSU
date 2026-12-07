package networking;

import com.github.bhlangonijr.chesslib.Board;
import org.java_websocket.WebSocket;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class GameManager {
    private final Map<String, GameRoom> games = new HashMap<>();
    // Tracks which game each connected player belongs to.
    private final Map<WebSocket, String> playerGames = new HashMap<>();
    private final Random random = new Random();
    /** Create a new game. */
    public synchronized GameRoom createGame(WebSocket player) {
        // Prevent a player from creating multiple games.
        if (playerGames.containsKey(player)) {
            return null;
        }
        String gameId;
        // Generate a unique six-digit room code.
        do {
            gameId = String.format("%06d",
                    random.nextInt(1000000));
        } while (games.containsKey(gameId));
        GameRoom game = new GameRoom(gameId, player);
        games.put(gameId, game);
        playerGames.put(player, gameId);
        return game;
    }

    /** Join an existing game. */
    public synchronized GameRoom joinGame(String gameId, WebSocket player) {
        if (playerGames.containsKey(player)) {
            return null;
        }
        GameRoom game = games.get(gameId);
        if (game == null || game.blackPlayer != null) {
            return null;
        }
        game.blackPlayer = player;
        game.lastActivity = Instant.now();
        playerGames.put(player, gameId);
        return game;
    }

    /** Retrieve a game by its ID. */
    public synchronized GameRoom getGame(String gameId) {
        return games.get(gameId);
    }

    /**Remove a game and both player references*/
    public synchronized void removeGame(String gameId) {
        GameRoom game = games.remove(gameId);
        if (game == null) {
            return;
        }
        playerGames.remove(game.whitePlayer);
        if (game.blackPlayer != null) {
            playerGames.remove(game.blackPlayer);
        }
    }

    /** Remove the game associated with a disconnected player*/
    public synchronized GameRoom removePlayer(WebSocket player) {
        String gameId = playerGames.get(player);
        if (gameId == null) {
            return null;
        }
        GameRoom game = games.get(gameId);
        removeGame(gameId);
        return game;
    }

    /** Remove rooms that have been waiting too long*/
    public synchronized Collection<GameRoom> cleanupExpiredRooms(Duration timeout) {
        Instant now = Instant.now();
        Collection<GameRoom> expired = new ArrayList<>();
        for (GameRoom game : new ArrayList<>(games.values())) {
            // Only clean up rooms waiting for a second player.
            if (game.blackPlayer == null && Duration.between(game.lastActivity, now).compareTo(timeout) >= 0) {
                expired.add(game);
                removeGame(game.gameId);
            }
        }
        return expired;
    }


    /** Represents one multiplayer chess room. */
    public static class GameRoom {
        public final String gameId;

        public final Board board;

        public final WebSocket whitePlayer;

        public WebSocket blackPlayer;

        public final Instant createdAt;

        public Instant lastActivity;

        public GameRoom(String gameId, WebSocket whitePlayer) {
            this.gameId = gameId;
            this.whitePlayer = whitePlayer;
            this.board = new Board();
            this.createdAt = Instant.now();
            this.lastActivity = Instant.now();
        }
    }
}