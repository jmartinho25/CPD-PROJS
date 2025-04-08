import java.io.*;
import java.net.Socket;
import java.util.List;

public class ClientHandler {

    public static void handle(Socket socket, List<Socket> clients) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

        out.write("Bem-vindo ao servidor de chat!\n");
        out.flush();

        String message;
        while ((message = in.readLine()) != null) {
            System.out.println("📩 Mensagem recebida: " + message);

            // Retransmite a mensagem para todos os clientes conectados
            for (Socket client : clients) {
                if (client != socket) { // Não envia de volta para o remetente
                    try {
                        BufferedWriter clientOut = new BufferedWriter(new OutputStreamWriter(client.getOutputStream()));
                        clientOut.write("Mensagem de outro cliente: " + message + "\n");
                        clientOut.flush();
                    } catch (IOException e) {
                        System.out.println("⚠️ Erro ao enviar mensagem para um cliente: " + e.getMessage());
                    }
                }
            }
        }

        socket.close();
    }
}
