import java.io.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class UserDatabase {
    private static final String USER_FILE = "users.dat";
    private final Map<String, User> users = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    public UserDatabase() {
        loadUsers();
    }

    private void loadUsers() {
        lock.writeLock().lock();
        try {
            File file = new File(USER_FILE);
            if (file.exists()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String[] parts = line.split(":", 3);
                        if (parts.length == 3) {
                            String saltAndHash = parts[1] + ":" + parts[2];
                            users.put(parts[0], new User(parts[0], saltAndHash));
                        }
                    }
                    System.out.println("Loaded " + users.size() + " users from file");
                } catch (IOException e) {
                    System.out.println("Error loading users: " + e.getMessage());
                }
            }else{
                System.out.println("No users file found. Starting with empty database.");
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void saveUsers() {
        lock.readLock().lock();
        try {
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(USER_FILE))) {
                for (User user : users.values()) {
                    writer.write(user.getUsername() + ":" + user.getHashedPassword());
                    writer.newLine();
                }
            } catch (IOException e) {
                System.out.println("Error saving users: " + e.getMessage());
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean registerUser(String username, String password) {
        lock.writeLock().lock();
        try {
            if (users.containsKey(username)) {
                return false;
            }

            String passwordHash = User.hashPassword(password);
            users.put(username, new User(username, passwordHash));
            saveUsers();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean authenticateUser(String username, String password) {
        lock.readLock().lock();
        try {
            User user = users.get(username);
            return user != null && user.checkPassword(password);
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean userExists(String username) {
        lock.readLock().lock();
        try {
            return users.containsKey(username);
        } finally {
            lock.readLock().unlock();
        }
    }
}