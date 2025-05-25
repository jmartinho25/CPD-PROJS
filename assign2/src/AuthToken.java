import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

public class AuthToken {
    private final String tokenValue;
    private final String username;
    private final long expirationTime;

    public AuthToken(String username, long expirationTimeMillis) {
        this.username = username;
        this.expirationTime = System.currentTimeMillis() + expirationTimeMillis;
        this.tokenValue = generateTokenValue();
    }

    // New constructor for loading tokens from file
    public AuthToken(String username, String tokenValue, long expirationTime) {
        this.username = username;
        this.tokenValue = tokenValue;
        this.expirationTime = expirationTime;
    }

    /// Generate a secure random token
    private String generateTokenValue() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) +
               "-" + UUID.randomUUID();
    }

    public boolean isValid() {
        return System.currentTimeMillis() < expirationTime;
    }

    public String getTokenValue() {
        return tokenValue;
    }

    public String getUsername() {
        return username;
    }

    public long getExpirationTime() {
        return expirationTime;
    }
}