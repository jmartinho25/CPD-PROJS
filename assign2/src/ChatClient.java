import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.locks.ReentrantLock;

public class ChatClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 12345;
    private static final String CLIENT_KEYSTORE = "client.keystore";
    private static final String CLIENT_TRUSTSTORE = "client.truststore";
    private static final String KEYSTORE_PASSWORD = "clientpass";
    private static final String TRUSTSTORE_PASSWORD = "123456";

    private final Socket socket;
    private final BufferedWriter writer;
    private String username;
    private ChatRoom currentRoom;
    private volatile boolean markedForRemoval = false;
    private final ReentrantLock clientLock = new ReentrantLock();
    private boolean authenticating = false;

    private String authToken = null;
    private boolean reconnecting = false;
    private static final int MAX_RECONNECT_ATTEMPTS = 5;
    /// 2 seconds
    private static final int RECONNECT_DELAY = 2000;

    // Add a method to store the authentication token
    public void setAuthToken(String token) {
        this.authToken = token;
    }

    // Add a method to get the authentication token
    public String getAuthToken() {
        return authToken;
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

    // Main method for running the client application
    public static void main(String[] args) {
        ChatClient chatClient = null;
        String savedAuthToken = null;
        String username = null;
        ChatRoom lastRoom = null;

        // Shutdown hook to handle Ctrl+C gracefully
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n🛑 Chat client shutting down...");
        }));

        while (true) {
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

                // Add to ChatClient.java after successful handshake
                SSLSession session = ((SSLSocket) socket).getSession();
                System.out.println("🔒 SSL/TLS Connection established!");
                System.out.println("🔒 Protocol: " + session.getProtocol());
                System.out.println("🔒 Cipher Suite: " + session.getCipherSuite());
                System.out.println("🔒 Peer Certificates: " + session.getPeerCertificates().length);
                System.out.println("🔒 Peer Identity: " + session.getPeerPrincipal().getName());

                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
                Scanner scanner = new Scanner(System.in);

                boolean reconnecting = (savedAuthToken != null);
                if (reconnecting) {
                    // Send reconnection request with token
                    out.write("RECONNECT " + savedAuthToken + "\n");
                    out.flush();

                    String response = in.readLine();
                    if (response.equals("RECONNECT_SUCCESS")) {
                        System.out.println("✅ Reconnection successful! Resuming session...");
                        chatClient = new ChatClient(socket, username);
                        chatClient.setAuthToken(savedAuthToken);
                        chatClient.setCurrentRoom(lastRoom);

                        // Skip normal authentication process
                    } else {
                        System.out.println("❌ Reconnection failed: " + response);
                        savedAuthToken = null; // Token might be expired, reset it
                        reconnecting = false;
                    }
                }

                if (!reconnecting) {
                    // Normal authentication process
                    out.write("NEW_CONNECTION\n");
                    out.flush();
                    // Proceed with normal authentication
                    boolean authenticated = handleAuthentication(in, out, scanner);
                    if (!authenticated) {
                        System.out.println("❌ Authentication failed. Will retry in " + (RECONNECT_DELAY/1000) + " seconds");
                        Thread.sleep(RECONNECT_DELAY);
                        continue;
                    }

                    System.out.println("✅ Authentication successful!");

                    // Extract token from successful authentication response
                    String tokenLine = in.readLine();
                    if (tokenLine.startsWith("TOKEN:")) {
                        savedAuthToken = tokenLine.substring(6).trim();
                        System.out.println("🔑 Received authentication token");
                    }

                    chatClient = new ChatClient(socket, username);
                    chatClient.setAuthToken(savedAuthToken);
                }


                // Use a volatile boolean to track connection status across threads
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
                                        connectionLost[0] = true;
                                        break;
                                    }
                                    System.out.println("✅ Re-authentication successful!");
                                } finally {
                                    reauthLock.unlock();
                                }
                                continue; // Skip printing the REAUTH message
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
                        System.exit(0); // Immediately exit the application when connection is lost
                    } catch (IOException e) {
                        connectionLock.lock();
                        try {
                            connectionLost[0] = true;
                        } finally {
                            connectionLock.unlock();
                        }
                        System.out.println("❌ Connection to server lost: " + e.getMessage());
                        System.exit(0); // Immediately exit the application when connection error occurs
                    }
                });
                listener.setDaemon(true); // Make this a daemon thread so it doesn't prevent app exit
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
                        System.exit(0); // Exit immediately on I/O errors
                    }
                }


                // Remember the last room before potential disconnection
                lastRoom = chatClient.getCurrentRoom();
                username = chatClient.getUsername();

            } catch (IOException e) {
                System.out.println("❌ Connection lost: " + e.getMessage());
                System.out.println("🔄 Attempting to reconnect in " + (RECONNECT_DELAY/1000) + " seconds...");
                try {
                    Thread.sleep(RECONNECT_DELAY);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            } catch (Exception e) {
                System.out.println("❌ Error connecting to server: " + e.getMessage());
                break;
            }
        }
    }

    private static boolean handleAuthentication(BufferedReader in, BufferedWriter out, Scanner scanner) throws IOException {

        boolean authenticated = false;
        boolean retry = false;
        while (!authenticated) {
            // Read the welcome message and options
            String line;

            while ((line = in.readLine()) != null) {
                System.out.println(line);

                // Check for maximum attempts message
                if (line.contains("Maximum authentication attempts reached")) {
                    return false;
                }
                // Check for retry message
                if (line.contains("Please try again")) {
                    break;
                }

                // Stop reading when we get to the choice prompt
                if (line.contains("Enter your choice:")) {
                    break;
                }
            }

            if(!retry) {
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
            retry = true;
        }

        return authenticated;
    }
}
