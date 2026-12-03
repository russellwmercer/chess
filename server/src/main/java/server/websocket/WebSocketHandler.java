package server.websocket;

import com.google.gson.Gson;
import io.javalin.websocket.*;
import org.eclipse.jetty.websocket.api.Session;
import service.WebSocketService;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorServerMessage;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    private final WebSocketService socketService;
    private final ConnectionManager connectionManager;

    public WebSocketHandler(WebSocketService service, ConnectionManager manager) {
        socketService = service;
        connectionManager = manager;
    }

    @Override
    public void handleMessage(WsMessageContext ctx) {
        Session session = ctx.session;
        try {
            UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
            switch (command.getCommandType()) {
                case CONNECT -> socketService.connect(command, session);
                case MAKE_MOVE -> { }
                case LEAVE -> { }
                case RESIGN -> { }
            }
        } catch (Exception e) {
            connectionManager.broadcastIndividual(session,
                    new ErrorServerMessage("Error: " + e.getMessage()));
        }
    }


    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
        connectionManager.removeConnection(ctx.session);
    }

    @Override
    public void handleConnect(WsConnectContext ctx) {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }
}
