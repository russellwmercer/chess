package server;

import dataaccess.*;
import dataaccess.memory.MemoryGameDAO;
import dataaccess.sql.SqlAuthDAO;
import dataaccess.sql.SqlGameDAO;
import dataaccess.sql.SqlUserDAO;
import io.javalin.*;
import server.websocket.ConnectionManager;
import server.websocket.WebSocketHandler;
import service.*;

public class Server {

    private final Javalin javalin;

    public Server() {
        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        // Register endpoints and exception handlers.
        UserDAO userDAO;
        GameDAO gameDAO;
        AuthDAO authDAO;

        // SQL needs to be in a try block, since they throw DataAccessExceptions. They need to be caught.
        try {
            gameDAO = new SqlGameDAO();
            userDAO = new SqlUserDAO();
            authDAO = new SqlAuthDAO();
        } catch (DataAccessException ex) {
            throw new RuntimeException("Error: unable to connect to the database", ex);
        }

        // Required to be first, creates a checker that is used by others.
        AuthChecker checker = new AuthChecker(authDAO);

        // Things generally for HTTP (Phases 1-5)
        ClearService clearService = new ClearService(gameDAO, userDAO, authDAO);
        ClearHandler clearHandler = new ClearHandler(clearService);

        RegisterService registerService = new RegisterService(userDAO, authDAO);
        RegisterHandler registerHandler = new RegisterHandler(registerService);

        LoginService loginService = new LoginService(userDAO, authDAO);
        LoginHandler loginHandler = new LoginHandler(loginService);

        LogoutService logoutService = new LogoutService(checker, authDAO);
        LogoutHandler logoutHandler = new LogoutHandler(logoutService);

        ListGamesService listGamesService = new ListGamesService(checker, gameDAO);
        ListGamesHandler listGamesHandler = new ListGamesHandler(listGamesService);

        CreateGameService createGameService = new CreateGameService(checker, gameDAO);
        CreateGameHandler createGameHandler = new CreateGameHandler(createGameService);

        JoinGameService joinGameService = new JoinGameService(checker, gameDAO);
        JoinGameHandler joinGameHandler = new JoinGameHandler(joinGameService);

        // Things for the websocket (Phase 6)
        ConnectionManager connectionManager = new ConnectionManager();
        WebSocketService webSocketService = new WebSocketService(gameDAO, checker, connectionManager);
        WebSocketHandler webSocketHandler = new WebSocketHandler(webSocketService, connectionManager);

        //Javalin paths for HTTP (phase 3-5 generally)
        javalin.post("/user", registerHandler::handle);
        javalin.delete("/db", clearHandler::handle);
        javalin.post("/session", loginHandler::handle);
        javalin.delete("/session", logoutHandler::handle);
        javalin.get("/game", listGamesHandler::handle);
        javalin.post("/game", createGameHandler::handle);
        javalin.put("/game", joinGameHandler::handle);

        //Javalin paths for websocket (phase 6)
        // Note to self about syntax: onConnect, onMessage, etc are like "post" from above. They are methods in Javalin.
        // These methods then call my methods. handler.handleConnect - this works because I implemented WsMessageHandler.
        javalin.ws("/ws", ws -> {
            ws.onConnect(webSocketHandler);
            ws.onMessage(webSocketHandler);
            ws.onClose(webSocketHandler);
        }); //Uses a lambda for brevity

        //Exceptions - one per exception type.
        javalin.exception(BadRequestException.class, (e, ctx) -> {
            ctx.status(400);
            ctx.result("{\"message\": \"Error: " + e.getMessage() + "\"}");
        });
        javalin.exception(AlreadyTakenException.class, (e, ctx) -> {
            ctx.status(403);
            ctx.result("{\"message\": \"Error: " + e.getMessage() + "\"}");
        });
        javalin.exception(UnauthorizedException.class, (e, ctx) -> {
            ctx.status(401);
            ctx.result("{\"message\": \"Error: " + e.getMessage() + "\"}");
        });
        javalin.exception(DataAccessException.class, (e, ctx) -> {
            ctx.status(500);
            ctx.result("{\"message\": \"Error: " + e.getMessage() + "\"}");
        });

    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
