import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class ChatRoom {
    private final String name;
    private final List<ChatClient> clients = new ArrayList<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private boolean aiRoom;
    private ChatBot aiBot;
    private final LinkedList<String> messageHistory = new LinkedList<>();

    // Constructor for creating a new chat room
    public ChatRoom(String name) {
        this.name = name;
        this.aiRoom = false;
    }

    // Function to get the name of the chat room
    public String getName() {
        return name;
    }

    // Function to add a client
    public void addClient(ChatClient client) {
        lock.writeLock().lock();
        try {
            if (!clients.contains(client)) {
                clients.add(client);
                broadcastMessage(null, client.getUsername() + " has joined the room.");
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    //Funtion to add an AI bot to the room

    public void addAiBot(ChatClient client){
        addClient(client);
        aiRoom = true;
        aiBot = (ChatBot) client;
    }

    // Function to remove a client
    public void removeClient(ChatClient client) {
        lock.writeLock().lock();
        try {
            if (clients.remove(client)) {
                broadcastMessage(null, client.getUsername() + " has left the room.");
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Function to broadcast a message to all clients in the room (except the sender)
    public void broadcastMessage(ChatClient sender, String message) {
        // Create a copy of clients list to avoid holding the lock during I/O operations
        List<ChatClient> clientsCopy;
        lock.readLock().lock();
        try {
            clientsCopy = new ArrayList<>(clients);
        } finally {
            lock.readLock().unlock();
        }

        // Using virtual threads for each client to avoid slow clients from blocking others
        for (ChatClient client : clientsCopy) {
            // Don't send back to sender
            if (sender != null && client.equals(sender)) {
                continue;
            }

            Thread.startVirtualThread(() -> {
                try {
                    BufferedWriter out = client.getWriter();
                    if (sender == null) {
                        // System message
                        out.write("[" + name + "] " + message + "\n");
                    } else {
                        // User message
                        out.write("[" + name + "] " + sender.getUsername() + ": " + message + "\n");
                    }
                    out.flush();
                } catch (IOException e) {
                    System.out.println("⚠️ Error sending message to client " + client.getUsername() + ": " + e.getMessage());
                    // Mark client for removal
                    client.markForRemoval(true);
                }
            });
        }

        // Add the message to the history
        lock.writeLock().lock();
        try {
            if (sender != null) {
                messageHistory.add(sender.getUsername() + ": " + message +"\n");
            } else {
                messageHistory.add(message); // System messages without a sender
            }
        } finally {
            lock.writeLock().unlock();
        }

        // If the room has an AI bot, let it respond to the message
        if (isAiRoom() && sender != null) {
            System.out.println("AI bot responding to message: " + message);
            String context = String.join("\n", messageHistory);
            aiBot.respondToMessage("just give a brief answear to the last message in this conversation without recapping the whole conversation, and without saying you are going to answear to it \n" + context);
            // If the AI bot generates a response, broadcast it
            String aiResponse = aiBot.getLastResponse(); // Assuming a method to retrieve the last response
            if (aiResponse != null) {
                broadcastMessage(null, "AI Bot: " + aiResponse);
                messageHistory.add("AI Bot: " + aiResponse);
            }
        }
    }

    // Function to get the number of clients
    public int getClientCount() {
        lock.readLock().lock();
        try {
            return clients.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    // Function to check if a client is present
    public boolean hasClient(ChatClient client) {
        lock.readLock().lock();
        try {
            return clients.contains(client);
        } finally {
            lock.readLock().unlock();
        }
    }
    //function to check id the room has an AI bot 
    public boolean isAiRoom(){
        return aiRoom;
    }
}
