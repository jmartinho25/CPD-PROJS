import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ChatServer {
    private static final int PORT = 12345;
    private static final Map<String, ChatRoom> rooms = new ConcurrentHashMap<>();
    private static final Map<Socket, ChatClient> clients = new ConcurrentHashMap<>();

    static {
        // Create default room
        rooms.put("lobby", new ChatRoom("lobby"));
    }

    public static void main(String[] args) {
        System.out.println("🟢 Chat server running on port " + PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept(); // Wait for clients

                // Create a new virtual thread to handle the client
                Thread.startVirtualThread(() -> {
                    try {
                        System.out.println("✅ New client connected: " + clientSocket.getInetAddress());
                        ClientHandler.handle(clientSocket, rooms, clients);
                    } catch (IOException e) {
                        System.out.println("⚠️ Error communicating with client: " + e.getMessage());
                    } finally {
                        ChatClient client = clients.remove(clientSocket);
                        if (client != null && client.getCurrentRoom() != null) {
                            client.getCurrentRoom().removeClient(client);
                        }
                        try {
                            clientSocket.close();
                        } catch (IOException ignored) {}
                    }
                });
            }

        } catch (IOException e) {
            System.out.println("❌ Error starting the server: " + e.getMessage());
        }
    }

    // Function to get a chat room by name, or create it if it doesn't exist
    public static ChatRoom getOrCreateRoom(String roomName) {
        return rooms.computeIfAbsent(roomName, ChatRoom::new);
    }
}
