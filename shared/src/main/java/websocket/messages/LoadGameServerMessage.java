package websocket.messages;

import model.GameData;

public class LoadGameServerMessage extends ServerMessage {
    private final GameData game;

    public LoadGameServerMessage(GameData game) {
        super(ServerMessageType.LOAD_GAME);
        this.game = game;
    }

    public GameData getGame() {
        return game;
    }
}
