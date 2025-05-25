import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import java.io.IOException;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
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

    private static final ReadWriteLock roomsLock = new ReentrantReadWriteLock();
    private static final ReadWriteLock clientsLock = new ReentrantReadWriteLock();

    public static final TokenManager tokenManager = new TokenManager();
    public static final Map<String, UserSession> userSessions = new HashMap<>();
    public static final ReadWriteLock sessionLock = new ReentrantReadWriteLock();


    static {
        // Create some initial rooms for testing
        rooms.put("general", new ChatRoom("general"));
        rooms.put("help", new ChatRoom("help"));
        rooms.put("random", new ChatRoom("random"));
    }

    public static void main(String[] args) {
        System.out.println("🟢 Chat server running on port " + PORT);

        sessionLock.writeLock().lock();
        try {
            Map<String, AuthToken> validTokens = tokenManager.getValidAuthTokens();
            int recreatedSessionCount = 0;
            for (AuthToken authToken : validTokens.values()) {
                if (!userSessions.containsKey(authToken.getUsername())) {
                    UserSession session = new UserSession(authToken.getUsername(), authToken.getTokenValue());
                    userSessions.put(authToken.getUsername(), session);
                    recreatedSessionCount++;
                }
            }
            if (recreatedSessionCount > 0) {
                System.out.println("✅ Recreated " + recreatedSessionCount + " user sessions from loaded valid tokens.");
            } else if (!validTokens.isEmpty()) {
                System.out.println("ℹ️ Valid tokens were loaded, but corresponding user sessions already existed or were not recreated.");
            } else {
                System.out.println("ℹ️ No valid tokens found to recreate user sessions.");
            }
        } finally {
            sessionLock.writeLock().unlock();
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("🛑 Server shutting down, saving state...");
            tokenManager.saveTokens();
            System.out.println("✅ Tokens saved successfully");
        }));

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
                        ClientHandler.handle(clientSocket, rooms, clients, roomsLock, clientsLock, userDatabase);
                    } catch (IOException e) {
                        System.out.println("⚠️ Error communicating with client: " + e.getMessage());
                    } finally {
                        ChatClient disconnectedClient = null;
                        clientsLock.writeLock().lock();
                        try {
                            disconnectedClient = clients.get(clientSocket);
                            if (disconnectedClient != null) {
                                clients.remove(clientSocket);
                                if (disconnectedClient.getCurrentRoom() != null) {
                                    disconnectedClient.getCurrentRoom().removeClient(disconnectedClient);
                                }
                                System.out.println("ℹ️ Client removed from active list: " + (disconnectedClient.getUsername() != null ? disconnectedClient.getUsername() : clientSocket.getInetAddress()));
                            }
                        } finally {
                            clientsLock.writeLock().unlock();
                        }

                        if (disconnectedClient != null && disconnectedClient.getUsername() != null && !disconnectedClient.getUsername().isEmpty()) {
                            String username = disconnectedClient.getUsername();
                            sessionLock.writeLock().lock();
                            try {
                                UserSession session = userSessions.remove(username);
                                if (session != null) {
                                    tokenManager.removeToken(session.getTokenValue());
                                } else {
                                    tokenManager.removeTokenForUser(username);
                                }
                            } finally {
                                sessionLock.writeLock().unlock();
                            }
                        }

                        try {
                            if (!clientSocket.isClosed()) {
                                clientSocket.close();
                            }
                        } catch (IOException ignored) {}
                        System.out.println("ℹ️ Client connection closed: " + clientSocket.getInetAddress());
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
                            Socket clientSocket = entry.getKey();
                            if (client.isMarkedForRemoval()) {
                                System.out.println("🧹 Cleaning up disconnected client: " + client.getUsername());
                                if (client.getCurrentRoom() != null) {
                                    client.getCurrentRoom().removeClient(client);
                                }

                                if (client.getUsername() != null && !client.getUsername().isEmpty()) {
                                    String username = client.getUsername();
                                    sessionLock.writeLock().lock();
                                    try {
                                        UserSession session = userSessions.remove(username);
                                        if (session != null) {
                                            tokenManager.removeToken(session.getTokenValue());
                                        } else {
                                            AuthToken removedToken = tokenManager.removeTokenForUser(username);
                                            if (removedToken != null) {
                                            }
                                        }
                                    } finally {
                                        sessionLock.writeLock().unlock();
                                    }
                                }
                                try {
                                    if (!clientSocket.isClosed()) clientSocket.close();
                                } catch (IOException e) {
                                    System.out.println("⚠️ Maintenance: Error closing socket for client " + client.getUsername() + ": " + e.getMessage());
                                }
                                return true;
                            }
                            return false;
                        });
                    } finally {
                        clientsLock.writeLock().unlock();
                    }

                    // Clean up expired tokens and sessions
                    List<String> expiredUsernames = tokenManager.removeExpiredTokensAndGetAffectedUsernames();
                    if (!expiredUsernames.isEmpty()) {
                        sessionLock.writeLock().lock();
                        try {
                            for (String username : expiredUsernames) {
                                UserSession removedSession = userSessions.remove(username);
                                if (removedSession != null) {
                                    System.out.println("🧹 Maintenance: Cleaned up session for user with expired token: " + username);
                                }
                            }
                        } finally {
                            sessionLock.writeLock().unlock();
                        }
                    }
                }
            } catch (InterruptedException e) {
                System.out.println("ℹ️ Maintenance thread interrupted: " + e.getMessage());
                Thread.currentThread().interrupt();
            }
        });
    }

    /// Method to create user session
    public static UserSession createUserSession(String username, ChatClient client) {
        sessionLock.writeLock().lock();
        try {
            // Create new token
            AuthToken token = tokenManager.createToken(username);

            // Create or update user session
            UserSession session = new UserSession(username, token.getTokenValue());
            session.setCurrentRoom(client.getCurrentRoom());
            userSessions.put(username, session);

            return session;
        } finally {
            sessionLock.writeLock().unlock();
        }
    }

    /// Method to find user session by token
    public static UserSession findSessionByToken(String tokenValue) {
        sessionLock.readLock().lock();
        try {
            String username = tokenManager.validateToken(tokenValue);
            if (username != null) {
                UserSession session = userSessions.get(username);
                if (session != null && session.getTokenValue().equals(tokenValue)) {
                    return session;
                } else if (session != null) {
                    System.out.println("⚠️ Token mismatch for user " + username + ". Session token: " + session.getTokenValue() + ", validated token: " + tokenValue);
                }
            }
            return null;
        } finally {
            sessionLock.readLock().unlock();
        }
    }

    public static UserSession findSessionByUsername(String username) {
        sessionLock.readLock().lock();
        try {
            return userSessions.get(username);
        } finally {
            sessionLock.readLock().unlock();
        }
    }
}