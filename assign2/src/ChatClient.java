import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class ChatClient {

    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 12345;

    public static void main(String[] args) {
        try (Socket socket = new Socket(SERVER_IP, SERVER_PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("🔵 Connected to server!");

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

            // Send user messages to the server
            while (true) {
                String userMsg = scanner.nextLine();
                out.write(userMsg + "\n");
                out.flush();
            }

        } catch (IOException e) {
            System.out.println("❌ Error connecting to server: " + e.getMessage());
        }
    }
}
