import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class TokenManager {
    private static final int TOKEN_LENGTH = 32; // 256 bits
    private static final long TOKEN_VALIDITY_SECONDS = 24 * 60 * 60; // 24 hours

    // Maps tokens to usernames
    private final Map<String, TokenInfo> tokenMap = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final SecureRandom random = new SecureRandom();

    // Token information class
    private static class TokenInfo {
        final String username;
        final Instant expiryTime;
        ChatRoom lastRoom;
        boolean inUse;  // Flag to check if token is currently being used

        TokenInfo(String username, Instant expiryTime) {
            this.username = username;
            this.expiryTime = expiryTime;
            this.lastRoom = null;
            this.inUse = false;
        }

        boolean isValid() {
            return Instant.now().isBefore(expiryTime);
        }
    }

    // Generate a new token for a user
    public String generateToken(String username) {
        lock.writeLock().lock();
        try {
            // Generate a secure random token
            byte[] tokenBytes = new byte[TOKEN_LENGTH];
            random.nextBytes(tokenBytes);
            
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
            
            // Store token with expiration time
            Instant expiry = Instant.now().plusSeconds(TOKEN_VALIDITY_SECONDS);
            tokenMap.put(token, new TokenInfo(username, expiry));
            
            System.out.println("🎫 Generated new token for user: " + username);
            return token;
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Validate a token and return the associated username if valid
    public String validateToken(String token) {
        lock.readLock().lock();
        try {
            TokenInfo info = tokenMap.get(token);
            if (info != null && info.isValid()) {
                // Check if token is already in use by another connection
                if (info.inUse) {
                    System.out.println("⚠️ Token for user " + info.username + " is already in use by another connection");
                    return null; // Return null to indicate token can't be used
                }
                
                System.out.println("🔑 Valid token for user: " + info.username);
                
                // Mark token as in use
                lock.readLock().unlock();
                lock.writeLock().lock();
                try {
                    // Recheck in case another thread modified it while we switched locks
                    info = tokenMap.get(token);
                    if (info != null && info.isValid() && !info.inUse) {
                        info.inUse = true;
                        return info.username;
                    } else {
                        return null;
                    }
                } finally {
                    lock.writeLock().unlock();
                    lock.readLock().lock();
                }
            }
            
            // If token exists but is expired, remove it
            if (info != null) {
                lock.readLock().unlock();
                lock.writeLock().lock();
                try {
                    tokenMap.remove(token);
                    System.out.println("⏰ Removed expired token for user: " + info.username);
                } finally {
                    lock.writeLock().unlock();
                    lock.readLock().lock();
                }
            }
            
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    // Update the last room for a user
    public void updateUserRoom(String token, ChatRoom room) {
        lock.writeLock().lock();
        try {
            TokenInfo info = tokenMap.get(token);
            if (info != null) {
                info.lastRoom = room;
                System.out.println("🏠 Updated room for user: " + info.username + " to " + 
                    (room != null ? room.getName() : "null"));
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Get the last room for a user
    public ChatRoom getUserLastRoom(String token) {
        lock.readLock().lock();
        try {
            TokenInfo info = tokenMap.get(token);
            return info != null ? info.lastRoom : null;
        } finally {
            lock.readLock().unlock();
        }
    }

    // Invalidate a token when user logs out
    public void invalidateToken(String token) {
        lock.writeLock().lock();
        try {
            tokenMap.remove(token);
            System.out.println("🗑️ Invalidated token");
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Release a token when a client disconnects
    public void releaseToken(String token) {
        lock.writeLock().lock();
        try {
            TokenInfo info = tokenMap.get(token);
            if (info != null) {
                info.inUse = false;
                System.out.println("🔓 Released token for user: " + info.username);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Clean up expired tokens
    public void cleanupExpiredTokens() {
        lock.writeLock().lock();
        try {
            tokenMap.entrySet().removeIf(entry -> !entry.getValue().isValid());
        } finally {
            lock.writeLock().unlock();
        }
    }
}
