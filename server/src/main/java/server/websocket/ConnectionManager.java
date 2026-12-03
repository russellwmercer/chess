package server.websocket;

import com.google.gson.Gson;
import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<Session, ConnectionInfoRecord> sessions = new ConcurrentHashMap<>();

    public void addConnection(Session session, ConnectionInfoRecord info) {
        sessions.put(session, info);
    }

    // Note to self, returns a record so that we don't need a find method
    public ConnectionInfoRecord removeConnection(Session session) {
        // .remove returns a record of the value it just deleted. So I can use it for find
        return sessions.remove(session);
    }

    public void broadcastAll(Integer targetGameID, Session excludeSession, ServerMessage message) {
        for (Session session : sessions.keySet()) {
            ConnectionInfoRecord record = sessions.get(session);
            if (record == null) {
                continue;
            }
            if (!record.gameID().equals(targetGameID)) {
                continue;
            }
            if (session.equals(excludeSession)) {
                continue;
            }
            broadcastIndividual(session, message);
        }
    }

    public void broadcastIndividual(Session session, ServerMessage message) {
        String json = new Gson().toJson(message);
        if (!session.isOpen()) {
            sessions.remove(session);
            return;
        }
        try {
            session.getRemote().sendString(json);
        } catch (IOException e) { //IO handles closed channels. Theoretically even though we check for closed ones,
            // it could still close before it sends the message and crash everything. Unlikely in this class but just in case
            sessions.remove(session);
        }
    }
}
