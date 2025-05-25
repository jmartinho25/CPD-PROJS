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
    private static final int RECONNECT_DELAY = 2000;
    private static ChatClient activeClientInstance;

    public void setAuthToken(String token) {
        this.authToken = token;
    }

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
        String savedAuthToken = null;
        String currentUsername = null;
        ChatRoom lastRoom = null;
        boolean userWantsToExit = false;

        // Shutdown hook to handle Ctrl+C gracefully
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n🛑 Chat client process is terminating...");
            if (activeClientInstance != null && activeClientInstance.socket != null && !activeClientInstance.socket.isClosed() && activeClientInstance.writer != null) {
                try {
                    activeClientInstance.writer.write("/quit\n");
                    activeClientInstance.writer.flush();
                    System.out.println("🔌 Sent /quit command to server.");
                } catch (IOException e) {
                    System.err.println("⚠️ Error sending /quit command on shutdown: " + e.getMessage());
                } finally {
                    try {
                        if (activeClientInstance.socket != null && !activeClientInstance.socket.isClosed()) {
                            activeClientInstance.socket.close();
                        }
                    } catch (IOException e) {
                        System.err.println("⚠️ Error closing socket on shutdown: " + e.getMessage());
                    }
                }
            } else {
                System.out.println("🔌 No active connection to notify. The client has correctly disconnected.");
            }
        }));
        while (!userWantsToExit) {
            SSLSocket socket = null;
            try {
                SSLContext sslContext = SSLContextProvider.getClientSSLContext(
                        CLIENT_KEYSTORE, KEYSTORE_PASSWORD, CLIENT_TRUSTSTORE, TRUSTSTORE_PASSWORD);
                SSLSocketFactory sslSocketFactory = sslContext.getSocketFactory();
                socket = (SSLSocket) sslSocketFactory.createSocket(SERVER_IP, SERVER_PORT);
                socket.startHandshake();

                SSLSession session = socket.getSession();
                System.out.println("🔒 SSL/TLS Connection established!");
                System.out.println("🔒 Protocol: " + session.getProtocol());
                System.out.println("🔒 Cipher Suite: " + session.getCipherSuite());
                System.out.println("🔒 Peer Certificates: " + session.getPeerCertificates().length);
                System.out.println("🔒 Peer Identity: " + session.getPeerPrincipal().getName());

                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
                Scanner scanner = new Scanner(System.in);

                boolean isReconnecting = (savedAuthToken != null && currentUsername != null);

                if (isReconnecting) {
                    out.write("RECONNECT " + savedAuthToken + "\n");
                    out.flush();
                    String response = in.readLine();
                    if (response != null && response.equals("RECONNECT_SUCCESS")) {
                        System.out.println("✅ Reconnection successful! Resuming session for " + currentUsername);
                        activeClientInstance = new ChatClient(socket, currentUsername);
                        activeClientInstance.setAuthToken(savedAuthToken);
                        activeClientInstance.setCurrentRoom(lastRoom);

                        String rejoinMsg = in.readLine();
                        if (rejoinMsg != null) System.out.println(rejoinMsg);

                    } else {
                        System.out.println("❌ Reconnection failed: " + (response != null ? response : "No response from server"));
                        savedAuthToken = null; // Token might be expired, reset it
                        currentUsername = null;
                        lastRoom = null;
                        isReconnecting = false; // Proceed to normal authentication
                    }
                }

                if (!isReconnecting) {
                    out.write("NEW_CONNECTION\n");
                    out.flush();
                    currentUsername = handleAuthenticationAndReturnUsername(in, out, scanner);
                    if (currentUsername == null) {
                        System.out.println("❌ Authentication failed. Will retry in " + (RECONNECT_DELAY / 1000) + " seconds");
                        socket.close(); // Close the current socket before retrying
                        Thread.sleep(RECONNECT_DELAY);
                        continue;
                    }

                    System.out.println("✅ Authentication successful as " + currentUsername + "!");

                    String tokenLine = in.readLine(); // Expect TOKEN: from server
                    if (tokenLine != null && tokenLine.startsWith("TOKEN:")) {
                        savedAuthToken = tokenLine.substring(6).trim();
                        System.out.println("🔑 Received authentication token");
                    } else {
                        System.out.println("❌ Did not receive token after authentication.");
                        socket.close();
                        Thread.sleep(RECONNECT_DELAY);
                        continue;
                    }
                    activeClientInstance = new ChatClient(socket, currentUsername);
                    activeClientInstance.setAuthToken(savedAuthToken);

                    // Server sends welcome messages after token
                    String serverWelcome;
                    while((serverWelcome = in.readLine()) != null) {
                        System.out.println(serverWelcome);
                        if(serverWelcome.contains("Type '/join <room>'")) break;
                        if(serverWelcome.trim().isEmpty() && System.lineSeparator().equals(serverWelcome)) break;
                    }
                }


                // Use a volatile boolean to track connection status across threads
                final boolean[] connectionLost = new boolean[]{false};
                final ReentrantLock connectionLock = new ReentrantLock();
                final ReentrantLock reauthLock = new ReentrantLock();
                final SSLSocket finalSocket = socket;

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

                                    String reAuthenticatedUsername = handleAuthenticationAndReturnUsername(in, out, scanner);
                                    if (reAuthenticatedUsername == null) {
                                        System.out.println("❌ Re-authentication failed. Disconnecting.");
                                        connectionLock.lock();
                                        try { connectionLost[0] = true; } finally { connectionLock.unlock(); }
                                        if (!finalSocket.isClosed()) finalSocket.close();
                                        break;
                                    }

                                    if(activeClientInstance != null) {
                                        activeClientInstance.setUsername(reAuthenticatedUsername);
                                    }
                                    // DO NOT update main's currentUsername here

                                    System.out.println("✅ Re-authentication successful as " + reAuthenticatedUsername + "!");

                                    String tokenLine = in.readLine();
                                    if (tokenLine != null && tokenLine.startsWith("TOKEN:")) {
                                        String newAuthToken = tokenLine.substring(6).trim();
                                        if(activeClientInstance != null) {
                                            activeClientInstance.setAuthToken(newAuthToken);
                                        }

                                        System.out.println("🔑 Received new authentication token");
                                    } else {
                                        System.out.println("❌ Did not receive new token after re-authentication. Disconnecting.");
                                        connectionLock.lock();
                                        try { connectionLost[0] = true; } finally { connectionLock.unlock(); }
                                        if (!finalSocket.isClosed()) finalSocket.close();
                                        break;
                                    }

                                    String postReauthMsg = in.readLine();
                                    if(postReauthMsg != null) System.out.println(postReauthMsg);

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
                    } catch (IOException e) {
                        connectionLock.lock();
                        try {
                            connectionLost[0] = true;
                        } finally { connectionLock.unlock(); }
                        if (!finalSocket.isClosed()) {
                             System.out.println("❌ Connection to server lost: " + e.getMessage());
                        }
                    } finally {
                        // Ensure main loop knows to break or attempt reconnect
                        connectionLock.lock();
                        try { connectionLost[0] = true; } finally { connectionLock.unlock(); }
                    }
                });
                listener.setDaemon(true);
                listener.start();

                // Send user messages to the server
                boolean connected = true;
                while (connected && !userWantsToExit) {
                    // Check connection status before processing
                    connectionLock.lock();
                    boolean isLost = connectionLost[0];
                    connectionLock.unlock();

                    if (isLost) break;

                    try {
                        if (finalSocket.isClosed() || !finalSocket.isConnected()) {
                            throw new IOException("Socket closed or not connected");
                        }
                        if (!reauthLock.isLocked()) {
                            if (scanner.hasNextLine()) {
                                String userMsg = scanner.nextLine();
                                if (activeClientInstance == null || activeClientInstance.writer == null) {
                                     System.out.println("❌ Client not properly initialized. Cannot send message.");
                                     break;
                                }

                                finalSocket.setSoTimeout(5000);
                                activeClientInstance.writer.write(userMsg + "\n");
                                activeClientInstance.writer.flush();
                                finalSocket.setSoTimeout(0);

                                if (userMsg.trim().equals("/quit")) {
                                    // Exit inner loop
                                    connected = false;
                                    // Signal main loop to exit
                                    userWantsToExit = true;
                                }
                            } else {
                                System.out.println("No input from scanner. Client might be shutting down.");
                                connected = false;
                                userWantsToExit = true;
                                break;
                            }

                        } else {
                            Thread.sleep(100);
                        }
                    } catch (IOException e) {
                        System.out.println("❌ Error sending message or connection issue: " + e.getMessage());
                        connected = false;
                    }
                }

                // If loop exited, connection is considered lost or user quit
                if (activeClientInstance != null) {
                    lastRoom = activeClientInstance.getCurrentRoom();
                    // Update main's tracking variables from the active instance,
                    // in case they were changed by re-authentication in the listener thread.
                    currentUsername = activeClientInstance.getUsername();
                    savedAuthToken = activeClientInstance.getAuthToken();
                }


            } catch (IOException e) {
                System.out.println("❌ Connection error: " + e.getMessage());
            } catch (InterruptedException e) {
                System.out.println("🔄 Client interrupted. Exiting...");
                userWantsToExit = true;
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.out.println("❌ An unexpected error occurred: " + e.getMessage());
                savedAuthToken = null; // Force fresh login
                currentUsername = null;
                lastRoom = null;
            } finally {
                if (socket != null && !socket.isClosed()) {
                    try {
                        socket.close();
                    } catch (IOException e) {
                        // Ignore
                    }
                }
                activeClientInstance = null;
                if (!userWantsToExit && !Thread.currentThread().isInterrupted()) {
                     System.out.println("🔄 Attempting to reconnect in " + (RECONNECT_DELAY / 1000) + " seconds...");
                     try {
                        Thread.sleep(RECONNECT_DELAY);
                     } catch (InterruptedException ie) {
                        System.out.println("Reconnect delay interrupted. Exiting...");
                        userWantsToExit = true;
                        Thread.currentThread().interrupt();
                     }
                }
            }
            if (Thread.currentThread().isInterrupted()) {
                System.out.println("Client exiting due to interruption.");
                break;
            }
        }
    }

    private static String handleAuthenticationAndReturnUsername(BufferedReader in, BufferedWriter out, Scanner scanner) throws IOException {
        String authenticatedUsername = null;

        while (true) {
            String line;
            boolean choicePromptFound = false;
            // System.out.println("Waiting for server prompt (e.g., 'Enter your choice:')..."); // Can be verbose
            while ((line = in.readLine()) != null) {
                System.out.println(line);
                if (line.contains("Maximum authentication attempts reached")) return null;
                if (line.contains("Disconnecting")) return null;
                if (line.contains("Enter your choice:")) {
                    choicePromptFound = true;
                    break;
                }
            }

            if (!choicePromptFound) {
                System.out.println("Connection closed by server during auth prompt."); return null;
            }

            String choice = scanner.nextLine().trim();
            out.write(choice + "\n");
            out.flush();

            String serverResponseAfterChoice = in.readLine();
            System.out.println(serverResponseAfterChoice);

            if (serverResponseAfterChoice == null) { System.out.println("Connection closed by server after sending choice."); return null; }

            if (serverResponseAfterChoice.contains("Invalid option")) {
                continue;
            }

            String usernameInput = scanner.nextLine().trim();
            out.write(usernameInput + "\n");
            out.flush();

            String passwordPrompt = in.readLine();
            System.out.println(passwordPrompt);
            if (passwordPrompt == null) { System.out.println("Connection closed by server before password prompt."); return null; }

            String passwordInput = scanner.nextLine().trim();
            out.write(passwordInput + "\n");
            out.flush();

            // Read authentication result
            String result = in.readLine();
            System.out.println(result);
            if (result == null) { System.out.println("Connection closed by server after sending credentials."); return null; }


            if (result.contains("successful")) {
                authenticatedUsername = usernameInput;
                return authenticatedUsername; // Successfully authenticated
            } else if (result.contains("Disconnecting")) {
                return null; // Server initiated disconnect
            }

        }

    }
}
