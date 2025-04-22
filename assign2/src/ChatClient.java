import java.io.*;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

public class ChatClient {
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 12345;

    private final Socket socket;
    private final BufferedWriter writer;
    private String username;
    private ChatRoom currentRoom;
    private final AtomicBoolean markedForRemoval = new AtomicBoolean(false);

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
        markedForRemoval.set(marked);
    }

    public boolean isMarkedForRemoval() {
        return markedForRemoval.get();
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

            // Thread to listen for messages from the server
            Thread listener = new Thread(() -> {
                try {
                    String serverMsg;
                    while ((serverMsg = in.readLine()) != null) {
                        System.out.println(serverMsg);
                    }
                } catch (IOException e) {
                    System.out.println("❌ Connection to server closed.");
                }
            });
            listener.start();

            /*System.out.println("Available commands:");
            System.out.println("/join <room> - Join a chat room");
            System.out.println("/leave - Leave the current room");
            System.out.println("/list - List all available rooms");
            System.out.println("/quit - Disconnect from the server");*/

            // Send user messages to the server
            boolean connected = true;
            while (connected) {
                String userMsg = scanner.nextLine();
                out.write(userMsg + "\n");
                out.flush();

                if (userMsg.equals("/quit")) {
                    connected = false;
                }
            }

        } catch (IOException e) {
            System.out.println("❌ Error connecting to server: " + e.getMessage());
        }
    }
}
