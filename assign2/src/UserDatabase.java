import javax.crypto.*;
import javax.crypto.spec.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.locks.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class UserDatabase {
    private static final String USER_FILE = "users.dat";
    private static final String MASTER_PASSWORD = "master-server-password";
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
                try {
                    // Read encrypted data
                    byte[] encryptedData = Files.readAllBytes(Paths.get(USER_FILE));

                    // Skip if file is empty
                    if (encryptedData.length == 0) {
                        return;
                    }

                    // Extract encrypted content
                    byte[] salt = Arrays.copyOfRange(encryptedData, 0, 16);
                    byte[] iv = Arrays.copyOfRange(encryptedData, 16, 32);
                    byte[] encrypted = Arrays.copyOfRange(encryptedData, 32, encryptedData.length);
                    // Decrypt content
                    String decryptedContent = decrypt(encrypted, salt, iv);

                    // Parse users from decrypted content
                    try (BufferedReader reader = new BufferedReader(new StringReader(decryptedContent))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            String[] parts = line.split(":", 3);
                            if (parts.length == 3) {
                                String saltAndHash = parts[1] + ":" + parts[2];
                                users.put(parts[0], new User(parts[0], saltAndHash));
                            }
                        }
                        System.out.println("Loaded " + users.size() + " users from encrypted file");
                    }
                } catch (IOException | GeneralSecurityException e) {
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
            StringBuilder content = new StringBuilder();
            for (User user : users.values()) {
                content.append(user.getUsername()).append(":")
                      .append(user.getHashedPassword()).append("\n");
            }

            try {
                // Generate salt
                SecureRandom random = new SecureRandom();
                byte[] salt = new byte[16];
                random.nextBytes(salt);

                // Generate random IV
                byte[] iv = new byte[16];
                random.nextBytes(iv);

                byte[] encryptedData = encrypt(content.toString(), salt, iv);
                byte[] dataToSave = new byte[salt.length + iv.length + encryptedData.length];
                System.arraycopy(salt, 0, dataToSave, 0, salt.length);
                System.arraycopy(iv, 0, dataToSave, salt.length, iv.length);
                System.arraycopy(encryptedData, 0, dataToSave, salt.length + iv.length, encryptedData.length);

                // Write to file
                Files.write(Paths.get(USER_FILE), dataToSave);

            } catch (IOException | GeneralSecurityException e) {
                System.out.println("Error saving users: " + e.getMessage());
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    // Encrypt string data using AES
    private byte[] encrypt(String content, byte[] salt, byte[] iv)
            throws GeneralSecurityException {
        SecretKey key = deriveKey(salt);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(iv));
        return cipher.doFinal(content.getBytes(StandardCharsets.UTF_8));
    }

    // Decrypt data using AES
    private String decrypt(byte[] data, byte[] salt, byte[] iv)
            throws GeneralSecurityException {
        SecretKey key = deriveKey(salt);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(iv));
        byte[] decrypted = cipher.doFinal(data);
        return new String(decrypted, StandardCharsets.UTF_8);
    }

    // Derive encryption key from master password
    private SecretKey deriveKey(byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(
            MASTER_PASSWORD.toCharArray(),
            salt,
            10000,
            256
        );
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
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