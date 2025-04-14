import java.io.BufferedWriter;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ChatRoom {
    private final String name;
    private final List<ChatClient> clients = new CopyOnWriteArrayList<>();

    // Constructor for creating a new chat room
    public ChatRoom(String name) {
        this.name = name;
    }

    // Function to get the name of the chat room
    public String getName() {
        return name;
    }

    // Function to add a client
    public void addClient(ChatClient client) {
        if (!clients.contains(client)) {
            clients.add(client);
            broadcastMessage(null, client.getUsername() + " has joined the room.");
        }
    }

    // Function to remove a client
    public void removeClient(ChatClient client) {
        clients.remove(client);
        broadcastMessage(null, client.getUsername() + " has left the room.");
    }

    // Function to broadcast a message to all clients in the room (except the sender)
    public void broadcastMessage(ChatClient sender, String message) {
        for (ChatClient client : clients) {
            // Don't send back to sender
            if (sender != null && client.equals(sender)) {
                continue;
            }

            try {
                BufferedWriter out = client.getWriter();
                if (sender == null) {
                    // System message
                    out.write("[" + name + "] " + message + "\n");
                } else {
                    // User message
                    out.write("[" + name + "] " + sender.getUsername() + ": " + message + "\n");
                }
                out.flush();
            } catch (IOException e) {
                System.out.println("⚠️ Error sending message to a client: " + e.getMessage());
            }
        }
    }

    // Function to get the number of clients
    public int getClientCount() {
        return clients.size();
    }

    // Function to check if a client is present
    public boolean hasClient(ChatClient client) {
        return clients.contains(client);
    }
}
