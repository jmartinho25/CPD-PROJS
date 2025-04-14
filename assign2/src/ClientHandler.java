import java.io.*;
import java.net.Socket;
import java.util.Map;

public class ClientHandler {

    public static void handle(Socket socket, Map<String, ChatRoom> rooms, Map<Socket, ChatClient> clients) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

        out.write("Welcome to the chat server!\n");
        out.write("Please enter your username: ");
        out.flush();

        String username = in.readLine();
        ChatClient client = new ChatClient(socket, username);
        clients.put(socket, client);
        
        // Add client to lobby by default
        ChatRoom lobby = rooms.get("lobby");
        lobby.addClient(client);
        client.setCurrentRoom(lobby);
        
        out.write("You have joined the lobby. Type /help for available commands.\n");
        out.flush();

        String message;
        try {
            while ((message = in.readLine()) != null) {
                System.out.println("📩 Message received from " + username + ": " + message);

                // Check if the message is valid and get specific error message if not
                String validationError = getValidationError(message);
                if (validationError != null) {
                    out.write("⚠️ Invalid message: " + validationError + "\n");
                    out.flush();
                    continue;
                }

                // Handle commands
                if (message.startsWith("/")) {
                    handleCommand(message, client, rooms, out);
                    continue;
                }

                // Send the message to all clients in the same room
                if (client.getCurrentRoom() != null) {
                    client.getCurrentRoom().broadcastMessage(client, message);
                } else {
                    out.write("You are not in any room. Use /join <room> to join a room.\n");
                    out.flush();
                }
            }
        } catch (IOException e) {
            System.out.println("⚠️ Client disconnected unexpectedly: " + e.getMessage());
        } finally {
            // Remove client from current room
            if (client.getCurrentRoom() != null) {
                client.getCurrentRoom().removeClient(client);
            }
            clients.remove(socket);
            socket.close();
        }
    }

    // Function to handle client commands
    private static void handleCommand(String message, ChatClient client, Map<String, ChatRoom> rooms, BufferedWriter out) throws IOException {
        String[] parts = message.split("\\s+", 2); // Split command and arguments
        String command = parts[0].substring(1).toLowerCase(); 

        switch (command) {
            case "join":
                if (parts.length < 2) {
                    out.write("Usage: /join <room>\n");
                    out.flush();
                    return;
                }
                
                String roomName = parts[1].trim();
                // Leave current room if any
                if (client.getCurrentRoom() != null) {
                    client.getCurrentRoom().removeClient(client);
                }
                
                // Join new room (create if doesn't exist)
                ChatRoom room = ChatServer.getOrCreateRoom(roomName);
                room.addClient(client);
                client.setCurrentRoom(room);
                out.write("You have joined room: " + roomName + "\n");
                out.flush();
                break;
                
            case "leave":
                if (client.getCurrentRoom() != null) {
                    String currentRoom = client.getCurrentRoom().getName();
                    client.getCurrentRoom().removeClient(client);
                    client.setCurrentRoom(null);
                    out.write("You have left room: " + currentRoom + "\n");
                } else {
                    out.write("You are not in any room.\n");
                }
                out.flush();
                break;
                
            case "list":
                out.write("Available rooms:\n");
                for (ChatRoom r : rooms.values()) {
                    out.write("- " + r.getName() + " (" + r.getClientCount() + " users)\n");
                }
                out.flush();
                break;
                
            case "help":
                out.write("Available commands:\n");
                out.write("/join <room> - Join a chat room\n");
                out.write("/leave - Leave the current room\n");
                out.write("/list - List all available rooms\n");
                out.write("/quit - Disconnect from the server\n");
                out.flush();
                break;
                
            case "quit":
                throw new IOException("Client requested disconnect");
                
            default:
                out.write("Unknown command: " + command + ". Type /help for available commands.\n");
                out.flush();
        }
    }

    // Validates the message and returns a specific error message if invalid, or null if the message is valid.
    private static String getValidationError(String message) {
        // Empty or null message
        if (message == null || message.trim().isEmpty()) {
            System.out.println("❌ Invalid message: empty or null");
            return "Message cannot be empty";
        }
        
        // Messages that are too long (above a reasonable limit)
        if (message.length() > 1000) {
            System.out.println("❌ Invalid message: exceeds maximum length of 1000 characters");
            return "Message exceeds maximum allowed length";
        }
        
        // Messages with non-printable characters
        if (message.chars().anyMatch(c -> (c < 32 && c != 9 && c != 10 && c != 13) || c == 127)) {
            System.out.println("❌ Invalid message: contains disallowed characters");
            return "Message contains disallowed characters";
        }
        
        // Check if the message contains inappropriate content (simple example)
        String[] forbiddenWords = {"badword1", "badword2", "inappropriate_content"};
        for (String word : forbiddenWords) {
            if (message.toLowerCase().contains(word.toLowerCase())) {
                System.out.println("❌ Invalid message: contains inappropriate content");
                return "Message contains inappropriate content";
            }
        }
            
        // Message is valid
        return null;
    }
    
}
