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

            System.out.println("🔵 Conectado ao servidor!");

            // Thread para ouvir mensagens do servidor
            Thread listener = new Thread(() -> {
                try {
                    String serverMsg;
                    while ((serverMsg = in.readLine()) != null) {
                        System.out.println(serverMsg);
                    }
                } catch (IOException e) {
                    System.out.println("❌ Conexão com o servidor encerrada.");
                }
            });
            listener.start();

            // Enviar mensagens do utilizador para o servidor
            while (true) {
                String userMsg = scanner.nextLine();
                out.write(userMsg + "\n");
                out.flush();
            }

        } catch (IOException e) {
            System.out.println("❌ Erro ao conectar ao servidor: " + e.getMessage());
        }
    }
}
