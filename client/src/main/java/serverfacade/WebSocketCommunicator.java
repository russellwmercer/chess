package serverfacade;

import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorServerMessage;
import websocket.messages.LoadGameServerMessage;
import websocket.messages.NotificationServerMessage;
import websocket.messages.ServerMessage;
import java.io.IOException;
import java.net.URI;

public class WebSocketCommunicator extends Endpoint {
    private final Session session;
    private final ServerMessageObserver observer;

    public WebSocketCommunicator(String url, ServerMessageObserver observer)
            throws ServerFacadeException {
        try {
            url = url.replace("http", "ws"); //Puts the ws instead of http
            URI socketURI = new URI(url + "/ws");
            this.observer = observer;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);
            this.session.addMessageHandler(String.class, message -> {
                try {
                    ServerMessage m = messageHelper(message);
                    observer.notify(m);
                } catch (Throwable t) {
                    System.out.println("Couldn't read message from server: " + t.getMessage());
                }
            });
        } catch (Exception ex) {
            throw new ServerFacadeException("Couldn't reach the game server.");
        }
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {}

    // Helper to get the right cubclass
    private ServerMessage messageHelper(String message) {
        Gson gson = new Gson();
        ServerMessage firstMessage = gson.fromJson(message, ServerMessage.class); //Do it once just so I can read the type of message it is.
        // If I do not change the first message, then serveral server message types will end up with missing fields.
        return switch (firstMessage.getServerMessageType()) { //Once it knows what type it is, it gets the message again as a subclass
            case LOAD_GAME -> gson.fromJson(message, LoadGameServerMessage.class);
            case ERROR -> gson.fromJson(message, ErrorServerMessage.class);
            case NOTIFICATION -> gson.fromJson(message, NotificationServerMessage.class);
        };
    }

    public void sendMessage(UserGameCommand command) throws ServerFacadeException {
        try {
            String json = new Gson().toJson(command);
            session.getBasicRemote().sendText(json);
        } catch (IOException ex) {
            throw new ServerFacadeException("Couldn't send your message. Connection lost.");
        }
    }

    public void close() throws ServerFacadeException {
        try {
            if (session.isOpen()) {
                session.close();
            }
        } catch (IOException ex) {
            throw new ServerFacadeException("The connection closed unexpectedly.");
        }
    }
}
