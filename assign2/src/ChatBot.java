import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.net.URISyntaxException;
import java.net.Socket;

public class ChatBot extends ChatClient {
    private final String botName;
    private static final String OLLAMA_API_URL = "http://localhost:11434/api/generate";
    private String lastResponse;

    public ChatBot(String botName, Socket socket) throws IOException {
        super(socket,botName); // Use the provided socket
        this.botName = botName;
    }

    public void respondToMessage(String message) {
        lastResponse = getOllamaResponse(message);
        if (lastResponse != null) {
            try {
                // Broadcast the response to the room (including the sender)
                sendMessage(lastResponse);
            } catch (Exception e) {
                System.out.println("❌ Error broadcasting message: " + e.getMessage());
            }
        }
    }

    public String getLastResponse() {
        return lastResponse;
    }

    public void sendMessage(String message) {
        ChatRoom room = getCurrentRoom();
        if (room != null) {
            // Replace "\n" with the actual newline character for proper formatting
            room.broadcastMessage(this, message.replace("\\n", "\n"));
        }
    }

    private String getOllamaResponse(String userMessage) {
        try {
            URL url = new URL("http://localhost:11434/api/generate");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);

            // Sanitize and escape the userMessage for JSON
            String sanitizedMessage = userMessage
                .replace("\\", "\\\\")  // Escape backslashes
                .replace("\"", "\\\"")  // Escape double quotes
                .replace("\n", "\\n")   // Escape newlines
                .replace("\r", "\\r");  // Escape carriage returns

            String payload = String.format(
                "{\"model\": \"llama3\", \"prompt\": \"%s\", \"stream\": false}",
                sanitizedMessage
            );
            System.out.println("Payload: " + payload);

            try (OutputStream os = connection.getOutputStream()) {
                os.write(payload.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }

            int status = connection.getResponseCode();
            System.out.println("Response Status: " + status); // Log the status

            if (status == 200) {
                try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        response.append(line);
                    }
                    System.out.println("Raw Response: " + response.toString());  // Log the raw response
                    return parseResponse(response.toString());
                }
            } else {
                System.out.println("⚠️ Ollama API error: " + status);
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8))) {
                    br.lines().forEach(System.out::println);
                }
            }
        } catch (IOException e) {
            System.out.println("❌ Connection error: " + e.getMessage());
        }
        return null;
    }

    private String parseResponse(String jsonResponse) {
        try {
            int textIndex = jsonResponse.indexOf("\"response\":\"");
            if (textIndex != -1) {
                int start = textIndex + 12;  // Skip the length of "\"response\":\""
                int end = jsonResponse.indexOf("\"", start);
                return jsonResponse.substring(start, end);
            }
        } catch (Exception e) {
            System.out.println("⚠️ Error parsing Ollama response: " + e.getMessage());
        }
        return "Sorry, I couldn't process that.";
    }
}