package edu.bil372.gamehub.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AuthorizationTest {
    private final AuthRepository users = Mockito.mock(AuthRepository.class);
    private final CurrentActor actor = new CurrentActor(users);
    private final PublisherOwnership publishers = new PublisherOwnership(actor, users);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void publisherOwnershipAndAdminAreCheckedAgainstCurrentDatabaseState() {
        AppPrincipal principal = new AppPrincipal(5, "player", "hash", true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(users.findById(5)).thenReturn(Optional.of(
                new AuthRepository.UserRow(5, "player", "hash", true, false)));
        when(users.ownsPublisher(5, 11)).thenReturn(false);

        assertEquals("FORBIDDEN", assertThrows(ApiException.class, actor::requireAdmin).code());
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> publishers.requireOwner(11)).code());
    }

    @Test
    void disabledSessionCannotActAsAdmin() {
        AppPrincipal principal = new AppPrincipal(5, "player", "hash", true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        when(users.findById(5)).thenReturn(Optional.of(
                new AuthRepository.UserRow(5, "player", "hash", false, true)));
        assertEquals("UNAUTHENTICATED", assertThrows(ApiException.class,
                actor::requireAdmin).code());
    }
}
