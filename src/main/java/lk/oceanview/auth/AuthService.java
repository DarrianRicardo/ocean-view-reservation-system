package lk.oceanview.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AuthService {
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final long SESSION_LIFETIME_MILLIS = 8 * 60 * 60 * 1000L;
    private final String username;
    private final byte[] passwordHash;
    private final byte[] salt = new byte[16];
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Long> sessions = new ConcurrentHashMap<>();

    public AuthService(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Administrator username and password must not be blank");
        }
        this.username = username;
        random.nextBytes(salt);
        this.passwordHash = hash(password.toCharArray());
    }

    public String login(String suppliedUsername, String suppliedPassword) {
        if (suppliedUsername == null || suppliedPassword == null
                || !MessageDigest.isEqual(username.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                suppliedUsername.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                || !MessageDigest.isEqual(passwordHash, hash(suppliedPassword.toCharArray()))) {
            throw new SecurityException("Invalid username or password");
        }
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        sessions.put(token, System.currentTimeMillis() + SESSION_LIFETIME_MILLIS);
        return token;
    }

    public boolean isAuthenticated(String token) {
        if (token == null) {
            return false;
        }
        Long expiresAt = sessions.get(token);
        if (expiresAt == null) {
            return false;
        }
        if (expiresAt < System.currentTimeMillis()) {
            sessions.remove(token, expiresAt);
            return false;
        }
        return true;
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    private byte[] hash(char[] password) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Password hashing is unavailable", exception);
        } finally {
            spec.clearPassword();
            java.util.Arrays.fill(password, '\0');
        }
    }
}
