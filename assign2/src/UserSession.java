public class UserSession {
    private final String username;
    private ChatRoom currentRoom;
    private final String tokenValue;
    private long lastActivity;

    public UserSession(String username, String tokenValue) {
        this.username = username;
        this.tokenValue = tokenValue;
        this.lastActivity = System.currentTimeMillis();
    }

    // Getters and setters
    public String getUsername() { return username; }
    public ChatRoom getCurrentRoom() { return currentRoom; }
    public void setCurrentRoom(ChatRoom room) { this.currentRoom = room; }
    public String getTokenValue() { return tokenValue; }
    public void updateActivity() { this.lastActivity = System.currentTimeMillis(); }
    public long getLastActivity() { return lastActivity; }
}