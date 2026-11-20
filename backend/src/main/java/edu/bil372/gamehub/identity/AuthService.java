package edu.bil372.gamehub.identity;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final AuthRepository users;
    private final PasswordEncoder encoder;

    public AuthService(AuthRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public AuthController.RegisteredUser register(AuthController.RegisterRequest request) {
        validate(request);
        long userId = users.insertUser(request.username(), request.email(), encoder.encode(request.password()));
        users.insertWallet(userId);
        return new AuthController.RegisteredUser(Long.toString(userId), request.username());
    }

    private void validate(AuthController.RegisterRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        if (request == null || request.username() == null || request.username().length() < 3
                || request.username().length() > 60 || request.username().isBlank()
                || !request.username().equals(request.username().trim())
                || "SYSTEM".equalsIgnoreCase(request.username())) {
            details.put("username", "3–60 karakterlik geçerli kullanıcı adı gerekli.");
        }
        if (request == null || request.email() == null || request.email().length() > 254
                || !EMAIL.matcher(request.email()).matches()) {
            details.put("email", "Geçerli, en fazla 254 karakterlik e-posta gerekli.");
        }
        int passwordBytes = request == null || request.password() == null ? 0
                : request.password().getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 8 || passwordBytes > 72) {
            details.put("password", "Parola 8–72 UTF-8 byte olmalı.");
        }
        if (!details.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Geçersiz kayıt bilgileri.", details);
        }
    }
}
