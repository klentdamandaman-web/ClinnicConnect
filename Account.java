package clinicconnect.model;

/** Login account. Only the salt and the PBKDF2 hash are stored, never the password. */
public class Account {
    private final String username;
    private final Role role;
    private final String salt;
    private final String hash;

    public Account(String username, Role role, String salt, String hash) {
        this.username = username; this.role = role; this.salt = salt; this.hash = hash;
    }
    public String getUsername() { return username; }
    public Role getRole() { return role; }
    public String getSalt() { return salt; }
    public String getHash() { return hash; }
}
