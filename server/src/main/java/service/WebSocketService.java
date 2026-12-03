package service;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import dataaccess.DataAccessException;
import dataaccess.GameDAO;
import model.AuthData;
import model.GameData;
import server.websocket.ConnectionInfoRecord;
import server.websocket.ConnectionManager;
import websocket.commands.*;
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

    // Note I am reusing AuthChecker from phase 5 that I made to verify the authtoken.
    public void connect(UserGameCommand command, Session session)
            throws UnauthorizedException, BadRequestException, DataAccessException {
        AuthData authData = authChecker.verify(command.getAuthToken()); //Checks auth it using a helper from last time
        GameData gameData = loadGame(command.getGameID()); //Loads the game data
        String username = authData.username();
        ChessGame.TeamColor color = findRole(authData, gameData);
        connectionManager.addConnection(session, new ConnectionInfoRecord(command.getGameID(), username));
        connectionManager.broadcastIndividual(session, new LoadGameServerMessage(gameData));
        broadcastAllConnect(username, command.getGameID(), session, color);
    }

    public void makeMove(MakeMoveUserCommand command, Session session)
            throws UnauthorizedException, BadRequestException, DataAccessException, InvalidMoveException {
        AuthData authData = authChecker.verify(command.getAuthToken());
        GameData gameData = loadGame(command.getGameID());
        ChessGame.TeamColor role = findRole(authData, gameData);
        if (role == null) {
            throw new UnauthorizedException("Unauthorized move. You are an observer.");
        }
        if (role != gameData.game().getTeamTurn()) {
            throw new UnauthorizedException("Unauthorized move. It is not your turn.");
        }
        ChessMove move = command.getMove();
        ChessGame game = gameData.game();
        game.makeMove(move);
        gameDAO.updateGame(gameData);
        connectionManager.broadcastAll(command.getGameID(), null,
                new LoadGameServerMessage(gameData));
        connectionManager.broadcastAll(command.getGameID(), session, new
                NotificationServerMessage(authData.username() + " moved " + move.getStartPosition().toString() +
                " to " + move.getEndPosition().toString()));
        String statusText = gameStatusNotificationText(gameData, role);
        if (statusText != null) {
            connectionManager.broadcastAll(command.getGameID(), null, new
                    NotificationServerMessage(statusText));
        }
    }

    public void resign(UserGameCommand command, Session session)
            throws UnauthorizedException, BadRequestException, DataAccessException {
        AuthData authData = authChecker.verify(command.getAuthToken()); //Checks auth it using a helper from last time
        GameData gameData = loadGame(command.getGameID()); //Loads the game data
        ChessGame.TeamColor role = findRole(authData, gameData);
        if (role == null) {
            throw new UnauthorizedException("You cannot resign. You are an observer.");
        }
        if (gameData.game().isGameOver()) {
            throw new BadRequestException("You cannot resign. The game is already over.");
        }
        gameData.game().setGameOver(true);
        gameDAO.updateGame(gameData); //Saves
        String user = usernameOnTeam(role, gameData);
        connectionManager.broadcastAll(command.getGameID(), null, new
                NotificationServerMessage(user + " resigned! Game over."));
    }

    public void leave(UserGameCommand command, Session session)
            throws UnauthorizedException, BadRequestException, DataAccessException {
        AuthData authData = authChecker.verify(command.getAuthToken()); //Checks auth it using a helper from last time
        GameData gameData = loadGame(command.getGameID()); //Loads the game data
        ChessGame.TeamColor role = findRole(authData, gameData);
        String announcement;
        if (role == null) {
            announcement = authData.username() + " has stopped observing game " +
                    command.getGameID() + ".";
        } else if (role == ChessGame.TeamColor.BLACK) {
            announcement = authData.username() + " has stopped playing as black.";
            gameData = new GameData(gameData.gameID(), gameData.whiteUsername(),
                    null, gameData.gameName(), gameData.game());
        } else {
            announcement = authData.username() + " has stopped playing as white.";
            gameData = new GameData(gameData.gameID(), null,
                    gameData.blackUsername(), gameData.gameName(), gameData.game());
        }
        connectionManager.removeConnection(session);
        gameDAO.updateGame(gameData);
        connectionManager.broadcastAll(command.getGameID(), session, new
                NotificationServerMessage(announcement));
    }

    // A helper for the notification when a move is made. It checks the status of the new game.
    private String gameStatusNotificationText(GameData gameData, ChessGame.TeamColor role) {
        ChessGame game = gameData.game();
        String self = usernameOnTeam(role, gameData);
        String opponent = usernameOnTeam(game.getTeamTurn(), gameData);
        if (game.isInStalemate(game.getTeamTurn())) {
            return "" + opponent + " has no moves left! It is a stalemate! Game over.";
        } else if (game.isInCheckmate(game.getTeamTurn())) {
            return "" + opponent + " is in checkmate! " + self + " wins! Game over.";
        } else if (game.isInCheck(game.getTeamTurn())) {
            return "" + opponent + " is in check! Careful!";
        }
        return null;
    }

    private String usernameOnTeam(ChessGame.TeamColor color, GameData gameData) {
        if (color == ChessGame.TeamColor.WHITE) {
            return gameData.whiteUsername();
        }
        return gameData.blackUsername();
    }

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
    private void broadcastAllConnect(String username, Integer gameID, Session session, ChessGame.TeamColor color) {
        String text;
        if (color == ChessGame.TeamColor.WHITE) {
            text = username + " joined as WHITE!";
        } else if (color == ChessGame.TeamColor.BLACK) {
            text = username + " joined as BLACK!";
        } else {text = username + " joined as an observer.";}
        connectionManager.broadcastAll(gameID, session, new NotificationServerMessage(text));
    }
}
