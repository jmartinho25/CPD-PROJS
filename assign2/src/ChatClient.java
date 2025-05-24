import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Scanner;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class ChatClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 12345;
    private static final String CLIENT_KEYSTORE = "client.keystore";
    private static final String CLIENT_TRUSTSTORE = "client.truststore";
    private static final String KEYSTORE_PASSWORD = "clientpass";
    private static final String TRUSTSTORE_PASSWORD = "123456";
    private static final String TOKEN_FILE = "client_token.txt"; // Single persistent token file

    // Locks for thread-safe access to shared state
    private static final ReentrantLock stateLock = new ReentrantLock();
    private static final ReadWriteLock tokenLock = new ReentrantReadWriteLock();
    
    // Shared state variables for reconnection
    private static volatile boolean reconnecting = false;
    private static volatile int reconnectAttempts = 0;
    private static volatile String savedToken = null;
    private static volatile String lastUsername = null; // Store the last successful username for better logs

    // Instance fields
    private final Socket socket;
    private final BufferedWriter writer;
    private String username;
    private ChatRoom currentRoom;
    private volatile boolean markedForRemoval = false;
    private final ReentrantLock clientLock = new ReentrantLock();
    private boolean authenticating = false;
    private String token;
    
    public String getToken() {
        return token;
    }
    
    public void setToken(String token) {
        this.token = token;
    }
    
    public void setAuthenticating(boolean authenticating) {
        this.authenticating = authenticating;
    }
    
    public boolean isAuthenticating() {
        return authenticating;
    }

    // Constructor for server-side client objects
    public ChatClient(Socket socket, String username) throws IOException {
        this.socket = socket;
        this.username = username;
        this.writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
    }

    // Function to get the username of the client
    public String getUsername() {
        return username;
    }

    // Function to set the username of the client
    public void setUsername(String username) {
        this.username = username;
    }

    // Function to get the writer for seding messages to this client
    public BufferedWriter getWriter() {
        return writer;
    }

    // Function to get client´s socket
    public Socket getSocket() {
        return socket;
    }

    // Function to get the current room of the client
    public ChatRoom getCurrentRoom() {
        return currentRoom;
    }

    //Function to get the current room of the client
    public void setCurrentRoom(ChatRoom room) {
        this.currentRoom = room;
    }

    public void markForRemoval(boolean marked) {
        clientLock.lock();
        try {
            this.markedForRemoval = marked;
        } finally {
            clientLock.unlock();
        }
    }

    public boolean isMarkedForRemoval() {
        clientLock.lock();
        try {
            return this.markedForRemoval;
        } finally {
            clientLock.unlock();
        }
    }

    // Function to compare two different clients
    @Override
    public boolean equals(Object obj) {
        if (obj instanceof ChatClient) {
            return socket.equals(((ChatClient)obj).socket);
        }
        return false;
    }

    // Save token to a file for reconnection
    private static void saveTokenToFile(String token) {
        try {
            Files.writeString(Paths.get(TOKEN_FILE), token);
            System.out.println("🔑 Token saved for future reconnection");
        } catch (IOException e) {
            System.out.println("⚠️ Could not save token: " + e.getMessage());
        }
    }
    
    // Load token from file
    private static String loadTokenFromFile() {
        try {
            if (Files.exists(Paths.get(TOKEN_FILE))) {
                String token = Files.readString(Paths.get(TOKEN_FILE)).trim();
                if (!token.isEmpty()) {
                    System.out.println("🔑 Found saved reconnection token");
                    return token;
                }
            }
        } catch (IOException e) {
            System.out.println("⚠️ Could not read token: " + e.getMessage());
        }
        return null;
    }
    
    // Delete token file
    private static void deleteTokenFile() {
        try {
            Files.deleteIfExists(Paths.get(TOKEN_FILE));
            System.out.println("🗑️ Deleted token file");
        } catch (IOException e) {
            System.out.println("⚠️ Could not delete token file: " + e.getMessage());
        }
    }

    // Main method for running the client application
    public static void main(String[] args) {
        final int maxReconnectAttempts = 5;
        final int reconnectDelay = 2000; // 2 seconds between attempts
        
        // Load saved token automatically
        tokenLock.writeLock().lock();
        try {
            savedToken = loadTokenFromFile();
            if (savedToken != null) {
                System.out.println("Will attempt to reconnect with saved token");
            } else {
                System.out.println("No saved token found. You will need to authenticate.");
            }
        } finally {
            tokenLock.writeLock().unlock();
        }
        
        while (true) {
            stateLock.lock();
            boolean shouldContinue;
            try {
                shouldContinue = reconnectAttempts <= maxReconnectAttempts;
                
                if (!shouldContinue) {
                    break;
                }
                
                if (reconnecting) {
                    System.out.println("🔄 Attempting to reconnect... (Attempt " + reconnectAttempts + "/" + maxReconnectAttempts + ")");
                    try {
                        Thread.sleep(reconnectDelay);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            } finally {
                stateLock.unlock();
            }
            
            try {
                // Get SSL context for the client
                SSLContext sslContext = SSLContextProvider.getClientSSLContext(
                        CLIENT_KEYSTORE, KEYSTORE_PASSWORD, CLIENT_TRUSTSTORE, TRUSTSTORE_PASSWORD);

                // Create SSL socket factory
                SSLSocketFactory sslSocketFactory = sslContext.getSocketFactory();

                // Create SSL socket
                SSLSocket socket = (SSLSocket) sslSocketFactory.createSocket(SERVER_IP, SERVER_PORT);

                // Start TLS handshake explicitly
                socket.startHandshake();

                SSLSession session = socket.getSession();
                System.out.println("🔒 SSL/TLS Connection established!");
                System.out.println("🔒 Protocol: " + session.getProtocol());
                System.out.println("🔒 Cipher Suite: " + session.getCipherSuite());
                
                stateLock.lock();
                try {
                    if (reconnecting) {
                        System.out.println("✅ Reconnected to server successfully!");
                        if (lastUsername != null) {
                            System.out.println("Attempting to resume session for user: " + lastUsername);
                        }
                        reconnectAttempts = 0; // Reset counter on successful reconnect
                    }
                } finally {
                    stateLock.unlock();
                }

                try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                     BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
                     Scanner scanner = new Scanner(System.in)) {

                    // Handle token-based reconnection or regular authentication
                    String serverPrompt = in.readLine(); // Welcome message
                    System.out.println(serverPrompt);
                    
                    String tokenPrompt = in.readLine(); // Token question
                    System.out.println(tokenPrompt);
                    
                    // Thread-safe token access
                    String currentToken;
                    tokenLock.readLock().lock();
                    try {
                        currentToken = savedToken;
                    } finally {
                        tokenLock.readLock().unlock();
                    }
                    
                    if (currentToken != null) {
                        System.out.println("Using saved reconnection token for automatic reconnection...");
                        out.write("yes\n");
                        out.flush();
                        
                        String tokenRequest = in.readLine(); // Provide token prompt
                        System.out.println(tokenRequest);
                        
                        out.write(currentToken + "\n");
                        out.flush();
                        
                        String tokenResponse = in.readLine(); // Token validation result
                        System.out.println(tokenResponse);
                        
                        if (tokenResponse.contains("Invalid") || tokenResponse.contains("expired")) {
                            // Token is invalid, delete it
                            deleteTokenFile();
                            
                            tokenLock.writeLock().lock();
                            try {
                                savedToken = null;
                            } finally {
                                tokenLock.writeLock().unlock();
                            }
                            
                            System.out.println("❌ Token invalid or expired. Manual authentication required.");
                        } else if (tokenResponse.contains("Welcome back")) {
                            // Extract username from welcome message if possible
                            int startIdx = tokenResponse.indexOf("Welcome back, ") + 14; // Length of "Welcome back, "
                            int endIdx = tokenResponse.indexOf("!");
                            if (startIdx > 14 && endIdx > startIdx) {
                                lastUsername = tokenResponse.substring(startIdx, endIdx);
                                System.out.println("✅ Automatically reconnected as: " + lastUsername);
                            }
                        }
                    } else {
                        out.write("no\n");
                        out.flush();
                    }

                    boolean authenticated = false;
                    boolean needAuth;
                    tokenLock.readLock().lock();
                    try {
                        needAuth = (savedToken == null);
                    } finally {
                        tokenLock.readLock().unlock();
                    }
                    
                    if (needAuth) {
                        try {
                            authenticated = handleAuthentication(in, out, scanner);
                        } catch (IOException e) {
                            System.out.println("❌ Error during authentication: " + e.getMessage());
                        }

                        if (!authenticated) {
                            System.out.println("❌ Authentication failed. Disconnecting.");
                            return;
                        }

                        System.out.println("✅ Authentication successful!");
                        
                        // Look for token in server response
                        String tokenLine = in.readLine();
                        System.out.println(tokenLine);
                        
                        if (tokenLine.startsWith("Your reconnection token:")) {
                            String newToken = tokenLine.substring(tokenLine.indexOf(":") + 1).trim();
                            
                            tokenLock.writeLock().lock();
                            try {
                                savedToken = newToken;
                            } finally {
                                tokenLock.writeLock().unlock();
                            }
                            
                            saveTokenToFile(newToken);
                        }
                        
                        String tokenNote = in.readLine();
                        System.out.println(tokenNote);
                    } else {
                        // Token was valid, we're already authenticated
                        authenticated = true;
                    }

                    // Thread-safe connection state tracking 
                    final boolean[] connectionLost = new boolean[]{false};
                    final ReentrantLock connectionLock = new ReentrantLock();
                    final ReentrantLock reauthLock = new ReentrantLock();

                    // Thread to listen for messages from the server
                    Thread listener = new Thread(() -> {
                        try {
                            String serverMsg;
                            while ((serverMsg = in.readLine()) != null) {
                                if (serverMsg.equals("REAUTHENTICATE")) {
                                    // Handle re-authentication
                                    reauthLock.lock();
                                    try {
                                        System.out.println("🔄 Re-authentication required. Please log in again.");
                                        if (!handleAuthentication(in, out, scanner)) {
                                            System.out.println("❌ Re-authentication failed. Disconnecting.");
                                            connectionLock.lock();
                                            try {
                                                connectionLost[0] = true;
                                            } finally {
                                                connectionLock.unlock();
                                            }
                                            break;
                                        }
                                        System.out.println("✅ Re-authentication successful!");
                                        
                                        // Look for new token in server response
                                        String tokenLine = in.readLine();
                                        System.out.println(tokenLine);
                                        
                                        if (tokenLine.startsWith("Your reconnection token:")) {
                                            String newToken = tokenLine.substring(tokenLine.indexOf(":") + 1).trim();
                                            
                                            tokenLock.writeLock().lock();
                                            try {
                                                savedToken = newToken;
                                                // Update the lastUsername if we can extract it
                                                int usernameStartIdx = tokenLine.lastIndexOf(" as ") + 4;
                                                if (usernameStartIdx > 4) {
                                                    lastUsername = tokenLine.substring(usernameStartIdx).trim();
                                                }
                                            } finally {
                                                tokenLock.writeLock().unlock();
                                            }
                                            
                                            saveTokenToFile(newToken);
                                        }
                                        
                                        String tokenNote = in.readLine();
                                        System.out.println(tokenNote);
                                    } finally {
                                        reauthLock.unlock();
                                    }
                                    continue; // Skip printing the REAUTH message
                                } else if (serverMsg.startsWith("Your reconnection token:")) {
                                    // Save new token if provided during the session
                                    String newToken = serverMsg.substring(serverMsg.indexOf(":") + 1).trim();
                                    
                                    tokenLock.writeLock().lock();
                                    try {
                                        savedToken = newToken;
                                    } finally {
                                        tokenLock.writeLock().unlock();
                                    }
                                    
                                    saveTokenToFile(newToken);
                                }
                                System.out.println(serverMsg);
                            }
                            
                            // If we reach here, the server closed the connection gracefully
                            connectionLock.lock();
                            try {
                                connectionLost[0] = true;
                            } finally {
                                connectionLock.unlock();
                            }
                            
                            System.out.println("❌ Connection to server closed.");
                            
                            // Try to reconnect automatically
                            stateLock.lock();
                            try {
                                reconnecting = true;
                                reconnectAttempts++;
                                
                                if (reconnectAttempts <= maxReconnectAttempts) {
                                    System.out.println("Will attempt to reconnect automatically shortly...");
                                } else {
                                    System.out.println("Maximum reconnection attempts reached.");
                                    System.exit(0);
                                }
                            } finally {
                                stateLock.unlock();
                            }
                            return;
                        } catch (IOException e) {
                            connectionLock.lock();
                            try {
                                connectionLost[0] = true;
                            } finally {
                                connectionLock.unlock();
                            }
                            
                            System.out.println("❌ Connection to server lost: " + e.getMessage());
                            
                            // Try to reconnect automatically
                            stateLock.lock();
                            try {
                                reconnecting = true;
                                reconnectAttempts++;
                                
                                if (reconnectAttempts <= maxReconnectAttempts) {
                                    System.out.println("Will attempt to reconnect automatically shortly...");
                                } else {
                                    System.out.println("Maximum reconnection attempts reached.");
                                    System.exit(0);
                                }
                            } finally {
                                stateLock.unlock();
                            }
                            return;
                        }
                    });
                    listener.start();

                    // Send user messages to the server
                    boolean connected = true;
                    while (connected) {
                        // Check connection status before processing
                        connectionLock.lock();
                        boolean isLost;
                        try {
                            isLost = connectionLost[0];
                        } finally {
                            connectionLock.unlock();
                        }

                        if (isLost) {
                            break;
                        }

                        try {
                            // Check if socket is still connected before waiting for user input
                            if (socket.isClosed() || !socket.isConnected()) {
                                throw new IOException("Connection closed");
                            }
                            
                            if (!reauthLock.isLocked()) {
                                String userMsg = scanner.nextLine();

                                // Set a short timeout to detect connection issues faster
                                socket.setSoTimeout(2000);

                                out.write(userMsg + "\n");
                                out.flush();

                                // Reset timeout
                                socket.setSoTimeout(0);

                                if (userMsg.trim().equals("/quit")) {
                                    connected = false;
                                    deleteTokenFile(); // Delete token file on explicit quit
                                }

                            } else {
                                // Re-authentication is in progress, wait a bit before checking again
                                try {
                                    Thread.sleep(100);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                }
                            }
                        } catch (IOException e) {
                            System.out.println("❌ Error connecting to server: " + e.getMessage());
                            connected = false;
                            
                            // Let the listener thread handle reconnection
                            connectionLock.lock();
                            try {
                                connectionLost[0] = true;
                            } finally {
                                connectionLock.unlock();
                            }
                            break;
                        }
                    }

                } catch (IOException e) {
                    System.out.println("❌ Error connecting to server: " + e.getMessage());
                    stateLock.lock();
                    try {
                        reconnecting = true;
                        reconnectAttempts++;
                    } finally {
                        stateLock.unlock();
                    }
                }
            } catch (Exception e){
                System.out.println("❌ Error connecting to server: " + e.getMessage());
                
                stateLock.lock();
                try {
                    reconnecting = true;
                    reconnectAttempts++;
                    
                    if (reconnectAttempts > maxReconnectAttempts) {
                        System.out.println("Maximum reconnection attempts reached. Exiting.");
                        break;
                    }
                } finally {
                    stateLock.unlock();
                }
            }
        }
    }

    private static boolean handleAuthentication(BufferedReader in, BufferedWriter out, Scanner scanner) throws IOException {

        boolean authenticated = false;
        while (!authenticated) {
            // Read the welcome message and options
            String line;

            while ((line = in.readLine()) != null) {
                System.out.println(line);

                // Check for maximum attempts message
                if (line.contains("Maximum authentication attempts reached")) {
                    return false;
                }

                // Stop reading when we get to the choice prompt
                if (line.contains("Enter your choice:")) {
                    break;
                }
            }

            String choice = scanner.nextLine();
            out.write(choice + "\n");
            out.flush();

            // Invalid option
            if (!choice.equals("1") && !choice.equals("2")) {
                String errorMsg = in.readLine();
                System.out.println(errorMsg);
                if (errorMsg.contains("Disconnecting")) {
                    return false;
                }
                continue; // Try again
            }

            System.out.println(in.readLine());
            String username = scanner.nextLine();
            out.write(username + "\n");
            out.flush();

            System.out.println(in.readLine());
            String password = scanner.nextLine();
            out.write(password + "\n");
            out.flush();

            // Read authentication result
            String result = in.readLine();
            System.out.println(result);

            if (result.contains("successful")) {
                authenticated = true;
            } else if (result.contains("Disconnecting")) {
                return false;
            }
        }

        return authenticated;
    }
}
