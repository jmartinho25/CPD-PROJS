import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import java.io.IOException;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class ChatServer {
    private static final int PORT = 12345;
    private static final String SERVER_KEYSTORE = "server.keystore";
    private static final String SERVER_TRUSTSTORE = "server.truststore";
    private static final String KEYSTORE_PASSWORD = "serverpass";
    private static final String TRUSTSTORE_PASSWORD = "123456";

    // Using HashMap with explicit locking instead of ConcurrentHashMap
    private static final Map<String, ChatRoom> rooms = new HashMap<>();
    private static final Map<Socket, ChatClient> clients = new HashMap<>();
    private static final UserDatabase userDatabase = new UserDatabase();
    private static final TokenManager tokenManager = new TokenManager();

    private static final ReadWriteLock roomsLock = new ReentrantReadWriteLock();
    private static final ReadWriteLock clientsLock = new ReentrantReadWriteLock();

    static {
        // Create some initial rooms for testing
        rooms.put("general", new ChatRoom("general"));
        rooms.put("help", new ChatRoom("help"));
        rooms.put("random", new ChatRoom("random"));
    }

    public static void main(String[] args) {
        System.out.println("🟢 Chat server running on port " + PORT);

        try {
            // Get SSL context for the server
            SSLContext sslContext = SSLContextProvider.getServerSSLContext(
                    SERVER_KEYSTORE, KEYSTORE_PASSWORD, SERVER_TRUSTSTORE, TRUSTSTORE_PASSWORD);
            SSLServerSocketFactory sslServerSocketFactory = sslContext.getServerSocketFactory();

            // Create SSL server socket
            SSLServerSocket serverSocket = (SSLServerSocket) sslServerSocketFactory.createServerSocket(PORT);

            // Enable mutual authentication
            serverSocket.setNeedClientAuth(true);

            // Start a maintenance thread to clean up disconnected clients
            startMaintenanceThread();

            while (true) {
                Socket clientSocket = serverSocket.accept(); // Wait for clients

                // Create a new virtual thread to handle the client
                Thread.startVirtualThread(() -> {
                    try {
                        System.out.println("✅ New client connected: " + clientSocket.getInetAddress());
                        ClientHandler.handle(clientSocket, rooms, clients, roomsLock, clientsLock, userDatabase, tokenManager);
                    } catch (IOException e) {
                        System.out.println("⚠️ Error communicating with client: " + e.getMessage());
                    } finally {
                        // Use write lock when removing clients
                        clientsLock.writeLock().lock();
                        try {
                            ChatClient client = clients.remove(clientSocket);
                            if (client != null && client.getCurrentRoom() != null) {
                                client.getCurrentRoom().removeClient(client);
                            }
                        } finally {
                            clientsLock.writeLock().unlock();
                        }
                        
                        try {
                            clientSocket.close();
                        } catch (IOException ignored) {}
                    }
                });
            }

        } catch (Exception e) {
            System.out.println("❌ Error starting the server: " + e.getMessage());
        }
    }

    // Function to get a chat room by name, or create it if it doesn't exist
    public static ChatRoom getOrCreateRoom(String roomName) {
        roomsLock.readLock().lock();
        try {
            ChatRoom room = rooms.get(roomName);
            if (room != null) {
                return room;
            }
        } finally {
            roomsLock.readLock().unlock();
        }

        // If room doesn't exist, acquire write lock to create it
        roomsLock.writeLock().lock();
        try {
            // Check again in case another thread created the room
            ChatRoom room = rooms.get(roomName);
            if (room == null) {
                room = new ChatRoom(roomName);
                rooms.put(roomName, room);
            }
            return room;
        } finally {
            roomsLock.writeLock().unlock();
        }
    }

    private static void startMaintenanceThread() {
        Thread.startVirtualThread(() -> {
            try {
                while (true) {
                    Thread.sleep(10000); // Run cleanup every 10 seconds
                    
                    clientsLock.writeLock().lock();
                    try {
                        // Clean up clients marked for removal
                        clients.entrySet().removeIf(entry -> {
                            ChatClient client = entry.getValue();
                            if (client.isMarkedForRemoval()) {
                                System.out.println("🧹 Cleaning up disconnected client: " + client.getUsername());
                                if (client.getCurrentRoom() != null) {
                                    client.getCurrentRoom().removeClient(client);
                                }
                                return true;
                            }
                            return false;
                        });
                    } finally {
                        clientsLock.writeLock().unlock();
                    }
                    
                    // Clean up expired tokens
                    tokenManager.cleanupExpiredTokens();
                }
            } catch (InterruptedException e) {
                System.out.println("Maintenance thread interrupted: " + e.getMessage());
            }
        });
    }
    
    public static TokenManager getTokenManager() {
        return tokenManager;
    }
}
