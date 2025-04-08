import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ChatServer {
    private static final int PORT = 12345;
    private static final List<Socket> clients = new CopyOnWriteArrayList<>(); // Lista de clientes conectados

    public static void main(String[] args) {
        System.out.println("🟢 Servidor de chat a correr na porta " + PORT);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept(); // Espera por clientes
                clients.add(clientSocket); // Adiciona o cliente à lista

                // Cria uma nova virtual thread para lidar com o cliente
                Thread.startVirtualThread(() -> {
                    try {
                        System.out.println("✅ Novo cliente conectado: " + clientSocket.getInetAddress());
                        ClientHandler.handle(clientSocket, clients); // Passa a lista de clientes
                    } catch (IOException e) {
                        System.out.println("⚠️ Erro ao comunicar com cliente: " + e.getMessage());
                    } finally {
                        clients.remove(clientSocket); // Remove o cliente ao desconectar
                        try {
                            clientSocket.close();
                        } catch (IOException ignored) {}
                    }
                });
            }

        } catch (IOException e) {
            System.out.println("❌ Erro ao iniciar o servidor: " + e.getMessage());
        }
    }
}
