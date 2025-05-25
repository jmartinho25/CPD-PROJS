import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class TokenManager {
    private final Map<String, AuthToken> tokenMap = new HashMap<>();
    /// username - tokenValue
    private final Map<String, String> userTokenMap = new HashMap<>();
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    /// 24 hours
    private static final long TOKEN_EXPIRATION = 24 * 60 * 60 * 1000;

    public AuthToken createToken(String username) {
        lock.writeLock().lock();
        try {
            // Invalidate any existing token for this user
            String existingToken = userTokenMap.get(username);
            if (existingToken != null) {
                tokenMap.remove(existingToken);
            }

            // Create new token
            AuthToken token = new AuthToken(username, TOKEN_EXPIRATION);
            tokenMap.put(token.getTokenValue(), token);
            userTokenMap.put(username, token.getTokenValue());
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
                return token.getUsername();
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void removeToken(String tokenValue) {
        lock.writeLock().lock();
        try {
            AuthToken token = tokenMap.get(tokenValue);
            if (token != null) {
                userTokenMap.remove(token.getUsername());
                tokenMap.remove(tokenValue);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
}