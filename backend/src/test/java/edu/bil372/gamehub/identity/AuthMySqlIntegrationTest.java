package edu.bil372.gamehub.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_test_isolated([?].*)?")
class AuthMySqlIntegrationTest {
    @Autowired AuthService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @MockitoSpyBean AuthRepository users;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_test_isolated", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    @Test
    @Transactional
    void registrationCreatesUserAndWalletInSameTransaction() {
        String username = "it_" + UUID.randomUUID().toString().replace("-", "");
        var created = service.register(new AuthController.RegisterRequest(
                username, username + "@example.test", "correct-password"));
        long userId = Long.parseLong(created.userId());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM wallets WHERE user_id = ?",
                Integer.class, userId));
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE user_id = ?",
                String.class, userId);
        assertNotEquals("correct-password", hash);
        assertTrue(encoder.matches("correct-password", hash));
        // Spring rolls back this test transaction; no test account remains.
    }

    @Test
    @Transactional
    void walletInsertFailureRollsBackTheUserInsert() {
        String username = "it_" + UUID.randomUUID().toString().replace("-", "");
        doThrow(new IllegalStateException("simulated wallet insert failure"))
                .when(users).insertWallet(anyLong());
        assertThrows(IllegalStateException.class, () -> service.register(
                new AuthController.RegisterRequest(username,
                        username + "@example.test", "correct-password")));
        TestTransaction.flagForRollback();
        TestTransaction.end();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username = ?",
                Integer.class, username));
    }
}
