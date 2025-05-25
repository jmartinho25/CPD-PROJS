import javax.security.sasl.AuthenticationException;
import java.io.*;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantLock;

public class ClientHandler {

    private static final ReentrantLock validationLock = new ReentrantLock();
    public static void handle(Socket socket, Map<String, ChatRoom> rooms, Map<Socket, ChatClient> clients,
                              ReadWriteLock roomsLock, ReadWriteLock clientsLock, UserDatabase userDatabase) throws IOException {
        // Set a timeout to avoid blocking operations from hanging indefinitely
        socket.setSoTimeout(30000); // 30 seconds timeout
        
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

        // Check first line for reconnection request
        String firstLine = in.readLine();
        if (firstLine != null && firstLine.startsWith("RECONNECT ")) {
            String token = firstLine.substring(10).trim();
            UserSession session = ChatServer.findSessionByToken(token);

            if (session != null) {
                // Valid token, restore session
                out.write("RECONNECT_SUCCESS\n");
                out.flush();

                // Create client with existing username
                ChatClient client = new ChatClient(socket, session.getUsername());

                // Add client to global clients map
                clientsLock.writeLock().lock();
                try {
                    clients.put(socket, client);
                } finally {
                    clientsLock.writeLock().unlock();
                }
                System.out.println("✅ Client reconnected: " + client.getUsername());

                // Rejoin the previous room if any
                if (session.getCurrentRoom() != null) {
                    // Ensure the room still exists
                    ChatRoom currentRoom = rooms.get(session.getCurrentRoom().getName());
                    if (currentRoom != null) {
                        currentRoom.addClient(client);
                        client.setCurrentRoom(currentRoom);
                        out.write("You have rejoined room: " + currentRoom.getName() + "\n");
                        out.flush();
                        System.out.println("✅ Client rejoined room: " + currentRoom.getName());
                    } else {
                        // Room no longer exists, client is not in any room
                        session.setCurrentRoom(null); // Update session state
                        out.write("Previous room no longer exists. You are not in any room.\n");
                        out.flush();
                    }
                } else {
                    System.out.println("✅ Client was not in any room before reconnecting.");
                    out.write("You were not in any room. Welcome back!\n");
                    out.flush();
                }

                // Update session activity time
                session.updateActivity();

                socket.setSoTimeout(0);

                // Continue with normal message handling
                processMessages(client, in, out, rooms, roomsLock, userDatabase);
                return;
            } else {
                // Invalid or expired token
                out.write("RECONNECT_FAILED Token expired or invalid\n");
                out.flush();
                // Continue with normal authentication
                // Read flag
                System.out.println("⚠️ Client attempted to reconnect with invalid token, proceeding to authentication.");
                System.out.println(in.readLine());
            }
        }

        out.write("Welcome to the chat server!\n");
        out.write("1. Login\n");
        out.write("2. Register\n");
        out.flush();

        String username = null;

        username = authentication(userDatabase, username, out, in);

        if (username == null) {
            System.out.println("⚠️ Client failed to authenticate, disconnecting gracefully.");
            return;
        };

        ChatClient client = new ChatClient(socket, username);

        // Create session and token
        UserSession session = ChatServer.createUserSession(username, client);
        // Send token to client
        out.write("TOKEN:" + session.getTokenValue() + "\n");
        out.flush();

        // Add client to global clients map
        clientsLock.writeLock().lock();
        try {
            clients.put(socket, client);
        } finally {
            clientsLock.writeLock().unlock();
        }
        
        // Welcome message and instructions
        out.write("\nWelcome, " + username + "! You are not in any chat room yet.\n");
        out.write("Here are the available rooms:\n");
        
        // List available rooms
        List<ChatRoom> roomsList;
        roomsLock.readLock().lock();
        try {
            roomsList = new ArrayList<>(rooms.values());
        } finally {
            roomsLock.readLock().unlock();
        }
        
        for (ChatRoom r : roomsList) {
            out.write("- " + r.getName() + " (" + r.getClientCount() + " users)\n");
        }
        
        out.write("\nType '/join <room>' to join a room or '/help' for available commands.\n");
        out.flush();

        try {
            socket.setSoTimeout(0); // Reset timeout for normal operation
            processMessages(client, in, out, rooms, roomsLock, userDatabase);
        } catch (IOException e) {
            System.out.println("⚠️ Client disconnected unexpectedly: " + e.getMessage());
            client.markForRemoval(true);
            throw e;
        } finally {
            // Remove client from current room
            if (client.getCurrentRoom() != null) {
                client.getCurrentRoom().removeClient(client);
            }
            
            clientsLock.writeLock().lock();
            try {
                clients.remove(socket);
            } finally {
                clientsLock.writeLock().unlock();
            }
            
            try {
                socket.close();
            } catch (IOException ignored) {}
        }
    }

    private static void processMessages(ChatClient client, BufferedReader in, BufferedWriter out,
                                      Map<String, ChatRoom> rooms, ReadWriteLock roomsLock,
                                      UserDatabase userDatabase) throws IOException {
        String message;
        while ((message = in.readLine()) != null) {
            final String currentMessage = message; // Make final for use in virtual thread
            // Create a virtual thread for message processing to avoid blocking I/O
            String finalUsername = client.getUsername();
            if (!client.isAuthenticating()) {
                Thread.startVirtualThread(() -> {
                    try {
                        System.out.println("📩 Message received from " + finalUsername + ": " + currentMessage);

                        // Check if the message is valid and get specific error message if not
                        String validationError = getValidationError(currentMessage);
                        if (validationError != null) {
                            out.write("⚠️ Invalid message: " + validationError + "\n");
                            out.flush();
                            return;
                        }

                        // Handle commands
                        if (currentMessage.startsWith("/")) {
                            handleCommand(currentMessage, client, rooms, out, roomsLock, userDatabase, in);
                            return;
                        }

                        // Send the message to all clients in the same room
                        if (client.getCurrentRoom() != null) {
                            client.getCurrentRoom().broadcastMessage(client, currentMessage);
                        } else {
                            out.write("You are not in any room. Use /join <room> to join a room.\n");
                            out.flush();
                        }
                    } catch (IOException e) {
                        System.out.println("⚠️ Processing message from " + finalUsername + ": " + e.getMessage());
                        client.markForRemoval(true);
                    }
                });
            } else {
                try {
                    out.write("1. Login\n");
                    out.write("2. Register\n");
                    out.flush();
                    String newUsername = authentication(userDatabase, null, out, in);
                    if (newUsername == null) {
                        client.markForRemoval(true);
                    } else {
                        client.setUsername(newUsername);
                        client.setAuthenticating(false);
                        System.out.println("✅ Client re-authenticated as " + newUsername);

                        // Create new session and token
                        UserSession newSession = ChatServer.createUserSession(newUsername, client);
                        // Send new token to client
                        out.write("TOKEN:" + newSession.getTokenValue() + "\n");
                        out.flush();

                        // Send welcome message after successful re-authentication
                        out.write("\nWelcome back as " + newUsername + "!\n");
                        out.write("Type '/join <room>' to join a room or '/help' for available commands.\n");
                        out.flush();
                    }
                } catch (IOException e) {
                    System.out.println("⚠️ Error during re-authentication: " + e.getMessage());
                    client.markForRemoval(true);
                }
            }
        }
    }

    private static String authentication(UserDatabase userDatabase, String username, BufferedWriter out, BufferedReader in) {
        int maxAttempts = 3;  // Maximum number of authentication attempts
        int attempts = 0;
        String choice = null;

        try{
            while (username == null && attempts < maxAttempts) {
                attempts++;

                try {
                    if (choice == null) {
                        out.write("Enter your choice: \n");
                        out.flush();
                        choice = in.readLine();
                    }

                    if (choice != null) {
                        switch (choice.trim()) {
                            case "1":
                                username = handleLogin(in, out, userDatabase);
                                break;
                            case "2":
                                username = handleRegistration(in, out, userDatabase);
                                break;
                            default:
                                out.write("Invalid option."+ choice + "Please try again.\n");
                                out.flush();
                                choice = null;
                                continue;
                        }
                    }

                    if (username == null && attempts < maxAttempts) {
                        out.write("Authentication failed.\n");
                        out.write("Attempts left: " + (maxAttempts - attempts) + "\n");
                        out.write("Please try again. \n");
                        out.flush();
                    }
                } catch (SocketTimeoutException e) {
                    System.out.println("⚠️ Login timeout: " + e.getMessage());
                    out.write("Login timeout. Disconnecting.\n");
                    out.flush();
                    return null;
                }
            }

            if (username == null) {
                out.write("Maximum authentication attempts reached. Disconnecting.\n");
                out.flush();
                return null;
            }
        } catch (IOException e) {
            System.out.println("I/O error during login: " + e.getMessage());
            return null;
        }
        return username;
    }

    private static String handleRegistration(BufferedReader in, BufferedWriter out, UserDatabase userDatabase) throws IOException {
        out.write("Choose a username:\n");
        out.flush();
        String username = in.readLine();

        if (username == null || username.trim().isEmpty()) {
            out.write("Invalid username. Disconnecting.\n");
            out.flush();
            return null;
        }

        if (userDatabase.userExists(username)) {
            out.write("Username already exists. Disconnecting.\n");
            out.flush();
            return null;
        }

        out.write("Choose a password:\n");
        out.flush();
        String password = in.readLine();

        if (password == null || password.trim().isEmpty()) {
            out.write("Invalid password. Disconnecting.\n");
            out.flush();
            return null;
        }

        if (userDatabase.registerUser(username, password)) {
            out.write("Registration successful! You are now logged in.\n");
            out.flush();
            return username;
        } else {
            out.write("Registration failed. Disconnecting.\n");
            out.flush();
            return null;
        }
    }

    private static String handleLogin(BufferedReader in, BufferedWriter out, UserDatabase userDatabase) throws IOException {
        out.write("Username:\n");
        out.flush();
        String username = in.readLine();

        out.write("Password:\n");
        out.flush();
        String password = in.readLine();

        if (username == null || password == null || username.trim().isEmpty() || password.trim().isEmpty()) {
            out.write("Invalid credentials.\n");
            out.flush();
            return null;
        }

        if (userDatabase.authenticateUser(username, password)) {
            out.write("Login successful!\n");
            out.flush();
            return username;
        } else {
            out.write("Invalid username or password. \n");
            out.flush();
            return null;
        }
    }

    // Function to handle client commands
    private static void handleCommand(String message, ChatClient client, Map<String, ChatRoom> rooms,
                                      BufferedWriter out, ReadWriteLock roomsLock, UserDatabase userDatabase, BufferedReader in) throws IOException {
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

                UserSession joinSession = ChatServer.findSessionByUsername(client.getUsername());
                if (joinSession != null) {
                    joinSession.setCurrentRoom(room);
                    joinSession.updateActivity();
                }

                out.write("You have joined room: " + roomName + "\n");
                out.flush();
                break;
                
            case "leave":
                if (client.getCurrentRoom() != null) {
                    String currentRoom = client.getCurrentRoom().getName();
                    client.getCurrentRoom().removeClient(client);
                    client.setCurrentRoom(null);

                    UserSession leaveSession = ChatServer.findSessionByUsername(client.getUsername());
                    if (leaveSession != null) {
                        leaveSession.setCurrentRoom(null);
                        leaveSession.updateActivity();
                    }

                    out.write("You have left room: " + currentRoom + "\n");
                } else {
                    out.write("You are not in any room.\n");
                }
                out.flush();
                break;
                
            case "list":
                out.write("Available rooms:\n");
                
                List<ChatRoom> roomsList;
                roomsLock.readLock().lock();
                try {
                    roomsList = new ArrayList<>(rooms.values());
                } finally {
                    roomsLock.readLock().unlock();
                }
                
                for (ChatRoom r : roomsList) {
                    out.write("- " + r.getName() + " (" + r.getClientCount() + " users)\n");
                }
                out.flush();
                break;
            case "bot":
                if (client.getCurrentRoom() != null) {
                    ChatBot bot = new ChatBot("AI_Bot", client.getSocket()); // Pass the client's socket
                    client.getCurrentRoom().broadcastMessage(bot, "AI bot has joined the room.");
                    client.getCurrentRoom().addAiBot(bot);
                    out.write("AI bot has joined the room.\n");
                } else {
                    out.write("You are not in any room. Use /join <room> to join a room.\n");
                }
                out.flush();
                break;
                
            case "help":
                out.write("Available commands:\n");
                out.write("/join <room> - Join a chat room\n");
                out.write("/leave - Leave the current room\n");
                out.write("/list - List all available rooms\n");
                out.write("/logout - Logout from the current user\n");
                out.write("/quit - Disconnect from the server\n");
                out.write("/bot - Start an AI chat bot in the current room\n");
                out.flush();
                break;
                
            case "quit":
                if (client.getUsername() != null) {
                    String username = client.getUsername();

                    // Leave current room if in one
                    if (client.getCurrentRoom() != null) {
                        client.getCurrentRoom().removeClient(client);
                    }

                    // Clean up token and session
                    ChatServer.sessionLock.writeLock().lock();
                    try {
                        UserSession session = ChatServer.userSessions.remove(username);
                        if (session != null) {
                            ChatServer.tokenManager.removeToken(session.getTokenValue());
                            System.out.println("🧹 Token cleaned up on quit for user: " + username);
                        } else {
                            // Session might have been removed already
                            AuthToken removedToken = ChatServer.tokenManager.removeTokenForUser(username);
                            if (removedToken != null) {
                                System.out.println("🧹 Token found and cleaned up on quit for user: " + username);
                            }
                        }
                    } finally {
                        ChatServer.sessionLock.writeLock().unlock();
                    }
                }
                throw new IOException("Client requested disconnect");

            case "logout":
                System.out.println("⚠️ Client requested logout ");
                String usernameToLogout = client.getUsername();
                if (client.getCurrentRoom() != null) {
                    client.getCurrentRoom().removeClient(client);
                    client.setCurrentRoom(null);
                }
                if (usernameToLogout != null && !usernameToLogout.isEmpty()) {
                    ChatServer.sessionLock.writeLock().lock();
                    try {
                        UserSession session = ChatServer.userSessions.remove(usernameToLogout);
                        if (session != null) {
                            ChatServer.tokenManager.removeToken(session.getTokenValue());
                            System.out.println("🗑️ Session and token removed for user: " + usernameToLogout + " due to logout.");
                        } else {
                            AuthToken removedToken = ChatServer.tokenManager.removeTokenForUser(usernameToLogout);
                            if (removedToken != null) {
                                System.out.println("🗑️ Token removed for user: " + usernameToLogout + " due to logout (session was not found).");
                            } else {
                                System.out.println("⚠️ No session or token found to remove for user: " + usernameToLogout + " during logout.");
                            }
                        }
                    } finally {
                        ChatServer.sessionLock.writeLock().unlock();
                    }
                }

                client.setAuthenticating(true);
                out.write("REAUTHENTICATE\n");
                out.flush();
                return;

            default:
                out.write("Unknown command: " + command + ". Type /help for available commands.\n");
                out.flush();
        }
    }

    // Validates the message and returns a specific error message if invalid, or null if the message is valid.
    private static String getValidationError(String message) {
        validationLock.lock();
        try {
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
        } finally {
            validationLock.unlock();
        }
    }
    
}
