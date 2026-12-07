package networking;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import java.net.URI;
import java.util.function.Consumer;

/**
 * Client side of the multiplayer connection. Wraps a WebSocket to the chess server and turns
 * JSON text into GameMessage objects and back. It holds no chess rules: the server validates
 * moves and decides the game state; this class only sends requests and passes replies along.
 * Thread rule: WebSocketClient calls onOpen, onMessage, onClose and onError on its own
 * network thread, NOT the JavaFX application thread. The listeners registered here therefore
 * run on that network thread, and the UI must hop back with Platform.runLater before touching
 * any controls (ChessApp does this in handleServerMessage and the connection listener).
 */
public class MultiplayerEngine extends WebSocketClient {

    // Converts GameMessage objects to JSON for sending and JSON back to objects on receipt.
    private final ObjectMapper mapper = new ObjectMapper();

    // This client's game and color, remembered from server replies. gameId is attached to every
    // move so the server knows which room it belongs to; playerColor is "WHITE" or "BLACK".
    private String gameId;
    private String playerColor;

    // Callbacks supplied by the UI. Either may be null until the UI registers one.
    private Consumer<GameMessage> messageListener;
    private Runnable connectionListener;

    /** Prepares a connection to the given address (for example ws://localhost:8080). */
    public MultiplayerEngine(String serverAddress) throws Exception {
        // new URI throws if the address is malformed, so a bad address fails here, not later.
        // Nothing is sent until connect() is called by the caller.
        super(new URI(serverAddress));
    }

    /** Called once the connection to the server is established; notifies the UI. */
    @Override
    public void onOpen(ServerHandshake handshake) {
        System.out.println("Connected to chess server!");
        if (connectionListener != null) {
            connectionListener.run();
        }
    }

    /** Receives one JSON text message from the server, parses it, and forwards it to the UI. */
    @Override
    public void onMessage(String message) {
        try {
            GameMessage received = mapper.readValue(message, GameMessage.class);
            // Remember the game ID and color so later requests (such as moves) can use them.
            if (received.gameId != null) {
                gameId = received.gameId;
            }
            if (received.color != null) {
                playerColor = received.color;
            }
            if (messageListener != null) {
                messageListener.accept(received);
            }
        } catch (Exception e) {
            // A malformed message is logged and ignored rather than closing the connection.
            System.err.println("Message error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /** Called when the connection closes, whether we closed it or the server did. */
    @Override
    public void onClose(int code, String reason, boolean remote) {
        System.out.println("Disconnected: " + reason);
    }

    /** Called when the connection fails or a network error occurs; only logged here. */
    @Override
    public void onError(Exception error) {
        error.printStackTrace();
    }

    /** Registers the UI callback that receives every parsed server message. */
    public void setMessageListener(
            Consumer<GameMessage> listener) {
        this.messageListener = listener;
    }

    /** Registers the UI callback that runs once when the connection opens. */
    public void setConnectionListener(Runnable listener) {
        this.connectionListener = listener;
    }

    /** Asks the server to create a room; the reply is a GAME_CREATED message. */
    public boolean createGame() {
        return sendMessage(new GameMessage("CREATE_GAME"));
    }

    /** Asks the server to join the room with this ID; the reply is GAME_JOINED or ERROR. */
    public boolean joinGame(String id) {
        GameMessage message = new GameMessage("JOIN_GAME");
        message.gameId = id;
        return sendMessage(message);
    }

    /**
     * Proposes a move in coordinate form (for example "e2", "e4"). promotion is the piece letter
     * for a pawn promotion (q, r, b, n) or null. The server checks legality and, if accepted,
     * answers both players with GAME_STATE.
     */
    public boolean sendMove(String from, String to, String promotion) {
        GameMessage message = new GameMessage("MOVE");
        message.gameId = gameId;
        message.from = from;
        message.to = to;
        message.promotion = promotion;
        return sendMessage(message);
    }

    /** Serializes a message to JSON and sends it. Returns false if not connected or on failure. */
    private boolean sendMessage(GameMessage message) {
        // Sending on a closed connection would throw, so check first and let the caller react.
        if (!isOpen()) {
            System.err.println("Not connected to server.");
            return false;
        }
        try {
            String json = mapper.writeValueAsString(message);
            send(json);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public String getPlayerColor() {
        return playerColor;
    }
}