package networking;

public class GameMessage {
    public String type;
    public String gameId;
    public String from;
    public String to;
    public String promotion;
    public String fen;
    public String color;
    public String message;

    public GameMessage(String type) {
        this.type = type;
    }
}
