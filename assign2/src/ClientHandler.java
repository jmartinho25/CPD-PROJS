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
        try {
            while ((message = in.readLine()) != null) {
                System.out.println("📩 Mensagem recebida: " + message);

                // Verifica se a mensagem é válida
                if (!isValidMessage(message)) {
                    out.write("⚠️ Mensagem inválida: não foi possível processar.\n");
                    out.flush();
                    continue;
                }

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
        } catch (IOException e) {
            System.out.println("⚠️ Cliente desconectado inesperadamente: " + e.getMessage());
        } finally {
            clients.remove(socket); // Remove o cliente da lista
            socket.close();
        }
    }

    private static boolean isValidMessage(String message) {
        // Exemplo de validação simples: verifica se a mensagem não está vazia
        return message != null && !message.trim().isEmpty();
    }
}
