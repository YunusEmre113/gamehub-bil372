package edu.bil372.gamehub.identity;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record AppPrincipal(long userId, String username, String passwordHash, boolean loginEnabled)
        implements UserDetails {
    @Serial private static final long serialVersionUID = 1L;

    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return username; }
    @Override public boolean isEnabled() {
        return loginEnabled && !"SYSTEM".equalsIgnoreCase(username);
    }
}
