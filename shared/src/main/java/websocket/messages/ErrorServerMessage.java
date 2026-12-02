package websocket.messages;

public class ErrorServerMessage extends ServerMessage {
    private final String errorMessage;

    public ErrorServerMessage(String errorMessage) {
        super(ServerMessageType.ERROR); // Note to self: unclear if super has to be first. New compilers care less
        this.errorMessage = errorMessage;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}
