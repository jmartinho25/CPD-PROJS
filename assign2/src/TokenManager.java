import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.stream.Collectors;

public class TokenManager {
    private final Map<String, AuthToken> tokenMap = new HashMap<>();
    /// username - tokenValue
    private final Map<String, String> userTokenMap = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    /// 24 hours
    private static final long TOKEN_EXPIRATION = 24 * 60 * 60 * 1000;

    private static final String TOKENS_FILE = "tokens.dat";
    private static final String TOKEN_MASTER_PASSWORD = "token-server-password";

    public TokenManager() {
        loadTokens();
    }

    private void loadTokens() {
        lock.writeLock().lock();
        try {
            File file = new File(TOKENS_FILE);
            if (file.exists()) {
                byte[] encryptedData = Files.readAllBytes(Paths.get(TOKENS_FILE));
                if (encryptedData.length == 0) {
                    System.out.println("ℹ️ Tokens file is empty. No tokens to load.");
                    if (file.length() == 0) {
                        file.delete();
                    }
                    return;
                }

                // Ensure enough data for salt and IV
                if (encryptedData.length < 32) {
                    System.out.println("⚠️ Tokens file is too short to contain valid encrypted data. Deleting corrupted file.");
                    file.delete();
                    return;
                }

                byte[] salt = Arrays.copyOfRange(encryptedData, 0, 16);
                byte[] iv = Arrays.copyOfRange(encryptedData, 16, 32);
                byte[] encrypted = Arrays.copyOfRange(encryptedData, 32, encryptedData.length);
                String decryptedContent = decrypt(encrypted, salt, iv);

                int loadedCount = 0;
                try (BufferedReader reader = new BufferedReader(new StringReader(decryptedContent))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.trim().isEmpty()) continue;
                        String[] parts = line.split(":", 3); // username:tokenValue:expirationTime
                        if (parts.length == 3) {
                            try {
                                String username = parts[0];
                                String tokenValue = parts[1];
                                long expirationTime = Long.parseLong(parts[2]);

                                AuthToken token = new AuthToken(username, tokenValue, expirationTime);
                                if (token.isValid()) {
                                    tokenMap.put(tokenValue, token);
                                    userTokenMap.put(username, tokenValue);
                                    loadedCount++;
                                } else {
                                    System.out.println("ℹ️ Loaded token for " + username + " is expired. Skipping.");
                                }
                            } catch (NumberFormatException e) {
                                System.out.println("⚠️ Error parsing expiration time for token line: " + line + " - " + e.getMessage());
                            }
                        } else {
                            System.out.println("⚠️ Invalid token line format: " + line);
                        }
                    }
                }
                if (loadedCount > 0) {
                    System.out.println("✅ Loaded " + loadedCount + " valid tokens into TokenManager from file.");
                }


                if (file.delete()) {
                    System.out.println("✅ Tokens file deleted after loading by TokenManager.");
                } else {
                    System.out.println("⚠️ Could not delete tokens file after loading by TokenManager.");
                }
            } else {
                System.out.println("ℹ️ No tokens file found ("+ TOKENS_FILE +"). Starting with empty token map.");
            }
        } catch (IOException | GeneralSecurityException e) {
            System.out.println("❌ Error loading tokens: " + e.getMessage());
            tokenMap.clear();
            userTokenMap.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void saveTokens() {
        lock.writeLock().lock();
        try {
            StringBuilder content = new StringBuilder();
            int savedCount = 0;
            for (AuthToken token : new ArrayList<>(tokenMap.values())) {
                if (token.isValid()) {
                    content.append(token.getUsername()).append(":")
                           .append(token.getTokenValue()).append(":")
                           .append(token.getExpirationTime()).append("\n");
                    savedCount++;
                }
            }

            if (savedCount == 0) {
                Files.deleteIfExists(Paths.get(TOKENS_FILE));
                System.out.println("ℹ️ No valid tokens to save. Tokens file cleared/deleted.");
                return;
            }

            SecureRandom random = new SecureRandom();
            byte[] salt = new byte[16];
            random.nextBytes(salt);
            byte[] iv = new byte[16];
            random.nextBytes(iv);

            byte[] encryptedData = encrypt(content.toString(), salt, iv);
            byte[] dataToSave = new byte[salt.length + iv.length + encryptedData.length];
            System.arraycopy(salt, 0, dataToSave, 0, salt.length);
            System.arraycopy(iv, 0, dataToSave, salt.length, iv.length);
            System.arraycopy(encryptedData, 0, dataToSave, salt.length + iv.length, encryptedData.length);

            Files.write(Paths.get(TOKENS_FILE), dataToSave);
            System.out.println("Saved " + savedCount + " tokens to encrypted file");

        } catch (IOException | GeneralSecurityException e) {
            System.out.println("❌ Error saving tokens: " + e.getMessage());
        } finally {
            lock.writeLock().unlock();
        }
    }

    private byte[] encrypt(String content, byte[] salt, byte[] iv)
            throws GeneralSecurityException {
        SecretKey key = deriveKey(salt);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(iv));
        return cipher.doFinal(content.getBytes(StandardCharsets.UTF_8));
    }

    private String decrypt(byte[] data, byte[] salt, byte[] iv)
            throws GeneralSecurityException {
        SecretKey key = deriveKey(salt);
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(iv));
        byte[] decrypted = cipher.doFinal(data);
        return new String(decrypted, StandardCharsets.UTF_8);
    }

    private SecretKey deriveKey(byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(
            TOKEN_MASTER_PASSWORD.toCharArray(),
            salt,
            10000,
            256
        );
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
    }

    public AuthToken createToken(String username) {
        lock.writeLock().lock();
        try {
            // Invalidate any existing token for this user
            String existingTokenValue = userTokenMap.remove(username);
            if (existingTokenValue != null) {
                tokenMap.remove(existingTokenValue);
                System.out.println("ℹ️ Replaced existing token for user: " + username);
            }

            // Create new token
            AuthToken token = new AuthToken(username, TOKEN_EXPIRATION);
            tokenMap.put(token.getTokenValue(), token);
            userTokenMap.put(username, token.getTokenValue());
            System.out.println("🔑 Token created for user: " + username);
            return token;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public String validateToken(String tokenValue) {
        lock.readLock().lock();
        try {
            AuthToken token = tokenMap.get(tokenValue);
            if (token != null && token.isValid()) {
                System.out.println("✅ Token validated successfully for user: " + token.getUsername());
                return token.getUsername();
            }
            System.out.println("❌ Token validation failed for token: " + tokenValue + (token == null ? ". Token not found." : ". Token expired."));
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, AuthToken> getValidAuthTokens() {
        lock.readLock().lock();
        try {
            return tokenMap.entrySet().stream()
                .filter(entry -> entry.getValue().isValid())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        } finally {
            lock.readLock().unlock();
        }
    }

    public AuthToken removeToken(String tokenValue) {
        lock.writeLock().lock();
        try {
            AuthToken removedToken = tokenMap.remove(tokenValue);
            if (removedToken != null) {
                userTokenMap.remove(removedToken.getUsername());
            }
            return removedToken;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public AuthToken removeTokenForUser(String username) {
        lock.writeLock().lock();
        try {
            String tokenValue = userTokenMap.remove(username);
            if (tokenValue != null) {
                AuthToken removedToken = tokenMap.remove(tokenValue);
                if (removedToken != null) {
                     System.out.println("🗑️ Token removed for user: " + username + " (Token: " + tokenValue + ")");
                }
                return removedToken;
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<String> removeExpiredTokensAndGetAffectedUsernames() {
        lock.writeLock().lock();
        try {
            List<String> affectedUsernames = new ArrayList<>();
            List<String> tokensToRemove = new ArrayList<>();

            for (Map.Entry<String, AuthToken> entry : tokenMap.entrySet()) {
                if (!entry.getValue().isValid()) {
                    tokensToRemove.add(entry.getKey());
                    // Avoid adding username multiple times if they had multiple (stale) entries somehow
                    if (!affectedUsernames.contains(entry.getValue().getUsername())) {
                        affectedUsernames.add(entry.getValue().getUsername());
                    }
                }
            }

            for (String tokenValue : tokensToRemove) {
                AuthToken removed = tokenMap.remove(tokenValue);
                if (removed != null) {
                    // Ensure corresponding userTokenMap entry is also removed
                    if (userTokenMap.get(removed.getUsername()) != null && userTokenMap.get(removed.getUsername()).equals(tokenValue)) {
                        userTokenMap.remove(removed.getUsername());
                    }
                    System.out.println("🧹 Expired token removed: " + tokenValue + " for user: " + removed.getUsername());
                }
            }
            return affectedUsernames;
        } finally {
            lock.writeLock().unlock();
        }
    }
}