package service;

import chess.ChessGame;
import dataaccess.DataAccessException;
import dataaccess.GameDAO;
import model.AuthData;
import model.GameData;
import server.websocket.ConnectionInfoRecord;
import server.websocket.ConnectionManager;
import websocket.commands.UserGameCommand;
import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.*;

public class WebSocketService {
    private final GameDAO gameDAO;
    private final AuthChecker authChecker;
    private final ConnectionManager connectionManager;

    public WebSocketService(GameDAO gameDAO, AuthChecker authChecker, ConnectionManager connectionManager) {
        this.gameDAO = gameDAO;
        this.authChecker = authChecker;
        this.connectionManager = connectionManager;
    }

    public void connect(UserGameCommand command, Session session)
            throws UnauthorizedException, BadRequestException, DataAccessException {
        AuthData authData = authChecker.verify(command.getAuthToken()); //Checks auth it using a helper from last time
        GameData gameData = loadGame(command.getGameID()); //Loads the game data
        String username = authData.username();
        ChessGame.TeamColor color = findRole(authData, gameData);
        connectionManager.addConnection(session, new ConnectionInfoRecord(command.getGameID(), username));
        connectionManager.broadcastIndividual(session, new LoadGameServerMessage(gameData));
        broadcastAllHelper(username, command.getGameID(), session, color);
    }

    // Note I am reusing AuthChecker from phase 5 that I made to verify the authtoken.
    // Helper to load the game.
    private GameData loadGame(Integer gameID) throws BadRequestException, DataAccessException {
        GameData gameData = gameDAO.getGame(gameID);
        if (gameData == null) {
            throw new BadRequestException("Game not found");
        }
        return gameData;
    }

    // Helper to determine if they are white, black, or an observer. Checks their authData versus the gamedata
    private ChessGame.TeamColor findRole(AuthData authData, GameData gameData) {
        if (authData.username().equals(gameData.whiteUsername())) {
            return ChessGame.TeamColor.WHITE;
        } else if (authData.username().equals(gameData.blackUsername())) {
            return ChessGame.TeamColor.BLACK;
        } else {return null;}
    }

    // Helper to keep short, and to send the broadcast to all
    private void broadcastAllHelper(String username, Integer gameID, Session session, ChessGame.TeamColor color) {
        String text;
        if (color == ChessGame.TeamColor.WHITE) {
            text = username + " joined as WHITE!";
        } else if (color == ChessGame.TeamColor.BLACK) {
            text = username + " joined as BLACK!";
        } else {text = username + " joined as an observer.";}
        connectionManager.broadcastAll(gameID, session, new NotificationServerMessage(text));
    }
}
