import java.io.*;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.locks.ReentrantLock;

public class ChatClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 12345;

    private final Socket socket;
    private final BufferedWriter writer;
    private String username;
    private ChatRoom currentRoom;
    private volatile boolean markedForRemoval = false;
    private final ReentrantLock clientLock = new ReentrantLock();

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
        try (Socket socket = new Socket(SERVER_IP, SERVER_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("🔵 Connected to server!");
            System.out.print("Enter your username: ");
            String username = scanner.nextLine();
            out.write(username + "\n");
            out.flush();

            // Use a volatile boolean to track connection status across threads
            final boolean[] connectionLost = new boolean[] { false };
            final ReentrantLock connectionLock = new ReentrantLock();

            // Thread to listen for messages from the server
            Thread listener = new Thread(() -> {
                try {
                    String serverMsg;
                    while ((serverMsg = in.readLine()) != null) {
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
                    
                    String userMsg = scanner.nextLine();
                    
                    // Set a short timeout to detect connection issues faster
                    socket.setSoTimeout(2000);
                    
                    out.write(userMsg + "\n");
                    out.flush();
                    
                    // Reset timeout
                    socket.setSoTimeout(0);

                    if (userMsg.equals("/quit")) {
                        connected = false;
                    }
                } catch (IOException e) {
                    System.out.println("❌ Error connecting to server: " + e.getMessage());
                    connected = false;
                    System.exit(0); // Exit immediately on I/O errors
                }
            }

        } catch (IOException e) {
            System.out.println("❌ Error connecting to server: " + e.getMessage());
        }
    }
}
