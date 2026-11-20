package edu.bil372.gamehub.identity;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentActor {
    private final AuthRepository users;

    public CurrentActor(AuthRepository users) { this.users = users; }

    public AuthRepository.UserRow requireActive() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AppPrincipal principal)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Giriş gerekli.");
        }
        return users.findById(principal.userId())
                .filter(user -> user.loginEnabled() && !"SYSTEM".equalsIgnoreCase(user.username()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Giriş gerekli."));
    }

    public AuthRepository.UserRow requireAdmin() {
        AuthRepository.UserRow user = requireActive();
        if (!user.admin()) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Yetki yok.");
        return user;
    }

    public AuthController.UserSummary summary() {
        AuthRepository.UserRow user = requireActive();
        return new AuthController.UserSummary(Long.toString(user.userId()), user.username(),
                user.admin(), users.publisherIds(user.userId()));
    }
}
