import java.io.*;
import java.net.Socket;
import java.util.List;

public class ClientHandler {

    public static void handle(Socket socket, List<Socket> clients) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

        out.write("Welcome to the chat server!\n");
        out.flush();

        String message;
        try {
            while ((message = in.readLine()) != null) {
                System.out.println("📩 Message received: " + message);

                // Check if the message is valid and get specific error message if not
                String validationError = getValidationError(message);
                if (validationError != null) {
                    out.write("⚠️ Invalid message: " + validationError + "\n");
                    out.flush();
                    continue;
                }

                // Broadcast the message to all connected clients
                for (Socket client : clients) {
                    if (client != socket) { // Don't send back to sender
                        try {
                            BufferedWriter clientOut = new BufferedWriter(new OutputStreamWriter(client.getOutputStream()));
                            clientOut.write("Message from another client: " + message + "\n");
                            clientOut.flush();
                        } catch (IOException e) {
                            System.out.println("⚠️ Error sending message to a client: " + e.getMessage());
                        }
                    }
                }
            }
        } catch (IOException e) {
            System.out.println("⚠️ Client disconnected unexpectedly: " + e.getMessage());
        } finally {
            clients.remove(socket); // Remove client from list
            socket.close();
        }
    }

    /**
     * Validates the message and returns a specific error message if invalid,
     * or null if the message is valid.
     */
    private static String getValidationError(String message) {
        // Empty or null message
        if (message == null || message.trim().isEmpty()) {
            System.out.println("❌ Invalid message: empty or null");
            return "Message cannot be empty";
        }
        
        // Messages that are too long (above a reasonable limit)
        if (message.length() > 1000) {
            System.out.println("❌ Invalid message: exceeds maximum length of 1000 characters");
            return "Message exceeds maximum alloweed length";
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
    
    private static boolean isValidMessage(String message) {
        return getValidationError(message) == null;
    }
}
