package lk.oceanview;

import lk.oceanview.auth.AuthService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {
    @Test
    void issuesAndRevokesBearerSessions() {
        AuthService auth = new AuthService("staff", "correct-horse");

        String token = auth.login("staff", "correct-horse");

        assertTrue(auth.isAuthenticated(token));
        auth.logout(token);
        assertFalse(auth.isAuthenticated(token));
    }

    @Test
    void rejectsIncorrectCredentials() {
        AuthService auth = new AuthService("staff", "correct-horse");

        assertThrows(SecurityException.class, () -> auth.login("staff", "wrong"));
        assertThrows(SecurityException.class, () -> auth.login("unknown", "correct-horse"));
    }
}
