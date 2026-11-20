package edu.bil372.gamehub.identity;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, AuthRepository users,
                                    SecurityContextRepository contexts, CsrfTokenRepository csrf,
                                    ObjectMapper json) throws Exception {
        http.csrf(config -> config.csrfTokenRepository(csrf))
                .securityContext(config -> config.securityContextRepository(contexts))
                .authorizeHttpRequests(config -> config
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf", "/api/genres",
                                "/api/games", "/api/games/**", "/api/market/listings").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").access((authentication, context) -> {
                            Object principal = authentication.get().getPrincipal();
                            boolean admin = principal instanceof AppPrincipal user && users.findById(user.userId())
                                    .map(row -> row.loginEnabled() && row.admin()
                                            && !"SYSTEM".equalsIgnoreCase(row.username()))
                                    .orElse(false);
                            return new AuthorizationDecision(admin);
                        })
                        .anyRequest().authenticated())
                .exceptionHandling(config -> config
                        .authenticationEntryPoint((request, response, exception) -> writeError(
                                response, json, HttpServletResponse.SC_UNAUTHORIZED,
                                "UNAUTHENTICATED", "Giriş gerekli."))
                        .accessDeniedHandler((request, response, exception) -> writeError(
                                response, json, HttpServletResponse.SC_FORBIDDEN,
                                exception instanceof CsrfException ? "INVALID_CSRF" : "FORBIDDEN",
                                exception instanceof CsrfException ? "CSRF doğrulaması başarısız." : "Yetki yok.")))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .addFilterAfter(new AccountStatusFilter(users, json), AnonymousAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(HttpServletResponse response, ObjectMapper json, int status,
                                   String code, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getWriter(), ApiError.of(code, message));
    }
}
