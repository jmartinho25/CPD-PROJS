import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ChatServer {
    private static final int PORT = 12345;
    private static final List<Socket> clients = new CopyOnWriteArrayList<>(); // List of connected clients

    public static void main(String[] args) {
        System.out.println("🟢 Chat server running on port " + PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept(); // Wait for clients
                clients.add(clientSocket); // Add client to the list

                // Create a new virtual thread to handle the client
                Thread.startVirtualThread(() -> {
                    try {
                        System.out.println("✅ New client connected: " + clientSocket.getInetAddress());
                        ClientHandler.handle(clientSocket, clients); // Pass the client list
                    } catch (IOException e) {
                        System.out.println("⚠️ Error communicating with client: " + e.getMessage());
                    } finally {
                        clients.remove(clientSocket); // Remove client on disconnect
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
}
