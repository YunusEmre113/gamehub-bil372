package edu.bil372.gamehub.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AuthServiceTest {
    private final AuthRepository users = Mockito.mock(AuthRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final AuthService service = new AuthService(users, encoder);

    @Test
    void registerWritesUserAndWalletWithoutStoringPlaintext() {
        when(users.insertUser(anyString(), anyString(), anyString())).thenReturn(9L);
        var result = service.register(new AuthController.RegisterRequest(
                "alice", "alice@example.com", "correct-password"));
        assertEquals("9", result.userId());
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(users).insertUser(Mockito.eq("alice"), Mockito.eq("alice@example.com"), hash.capture());
        org.junit.jupiter.api.Assertions.assertTrue(encoder.matches("correct-password", hash.getValue()));
        verify(users).insertWallet(9L);
    }

    @Test
    void invalidRegistrationReportsFieldErrors() {
        ApiException error = assertThrows(ApiException.class, () -> service.register(
                new AuthController.RegisterRequest("SYSTEM", "bad", "short")));
        assertEquals("VALIDATION_ERROR", error.code());
        assertEquals(3, error.details().size());
        Mockito.verifyNoInteractions(users);
    }
}
