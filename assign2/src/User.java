public class User {
    private final String username;
    private final String hashedPassword;

    public User(String username, String hashedPassword) {
        this.username = username;
        this.hashedPassword = hashedPassword;
    }

    public String getUsername() {
        return username;
    }

    public String getHashedPassword() {
        return hashedPassword;
    }

    public boolean checkPassword(String password) {
        return hashedPassword.equals(hashPassword(password));
    }

    public static String hashPassword(String password) {
        // TODO - define proper hashing
        return String.valueOf(password.hashCode());
    }
}
