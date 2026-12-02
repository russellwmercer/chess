package websocket.commands;

import chess.ChessMove;

public class MakeMoveUserCommand extends UserGameCommand {
    private final ChessMove move;

    // Note to self: only needs the three values because it uses super that is specific to the made move.
    public MakeMoveUserCommand(String authToken, Integer gameID, ChessMove move) {
        super(CommandType.MAKE_MOVE, authToken, gameID); // Calls the higher level to make its part of the object
        this.move = move;
    }

    public ChessMove getMove() {
        return move;
    }
}

