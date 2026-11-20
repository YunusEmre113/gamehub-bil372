package edu.bil372.gamehub.identity;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final AuthRepository users;

    public DatabaseUserDetailsService(AuthRepository users) { this.users = users; }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return users.findByUsername(username)
                .map(user -> (UserDetails) new AppPrincipal(user.userId(), user.username(),
                        user.passwordHash(), user.loginEnabled()))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }
}
