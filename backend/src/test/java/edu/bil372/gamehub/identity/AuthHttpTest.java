package edu.bil372.gamehub.identity;

import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import edu.bil372.gamehub.wallet.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class AuthHttpTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder encoder;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;
    @MockitoBean AuthService registration;

    @Test
    void csrfIsRequiredForRegistrationAndLogin() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json")
                .content("{\"username\":\"alice\",\"email\":\"a@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF"));
        mvc.perform(post("/api/auth/login").contentType("application/json")
                .content("{\"username\":\"alice\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF"));
    }

    @Test
    void registrationNeedsTokenAndDoesNotAuthenticate() throws Exception {
        when(registration.register(any())).thenReturn(new AuthController.RegisteredUser("7", "alice"));
        var csrfResult = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token", notNullValue())).andReturn();
        JsonNode token = json.readTree(csrfResult.getResponse().getContentAsString());
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        mvc.perform(post("/api/auth/register").session(session)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType("application/json")
                .content("{\"username\":\"alice\",\"email\":\"a@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.userId").value("7"));
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void loginPersistsSessionThenLogoutInvalidatesIt() throws Exception {
        AuthRepository.UserRow player = new AuthRepository.UserRow(1, "player",
                encoder.encode("correct-password"), true, false);
        when(users.findByUsername("player")).thenReturn(Optional.of(player));
        when(users.findById(1)).thenReturn(Optional.of(player));
        when(users.publisherIds(1)).thenReturn(List.of("12"));

        var first = mvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);
        String beforeLoginSessionId = session.getId();
        JsonNode firstToken = json.readTree(first.getResponse().getContentAsString());
        mvc.perform(post("/api/auth/login").session(session).contentType("application/json")
                .header("X-CSRF-TOKEN", firstToken.get("token").asText())
                .content("{\"username\":\"player\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.userId").value("1"))
                .andExpect(jsonPath("$.publisherIds[0]").value("12"));
        assertNotEquals(beforeLoginSessionId, session.getId());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("player"));

        var refreshed = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        JsonNode logoutToken = json.readTree(refreshed.getResponse().getContentAsString());
        assertNotEquals(firstToken.get("token").asText(), logoutToken.get("token").asText());
        mvc.perform(post("/api/auth/logout").session(session)
                .header("X-CSRF-TOKEN", logoutToken.get("token").asText()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordDisabledAndSystemReturnSameError() throws Exception {
        String hash = encoder.encode("correct-password");
        when(users.findByUsername("player")).thenReturn(Optional.of(
                new AuthRepository.UserRow(1, "player", hash, true, false)));
        when(users.findByUsername("disabled")).thenReturn(Optional.of(
                new AuthRepository.UserRow(2, "disabled", hash, false, false)));
        when(users.findByUsername("SYSTEM")).thenReturn(Optional.of(
                new AuthRepository.UserRow(3, "SYSTEM", hash, true, false)));
        for (String credentials : List.of(
                "{\"username\":\"player\",\"password\":\"wrong\"}",
                "{\"username\":\"disabled\",\"password\":\"correct-password\"}",
                "{\"username\":\"SYSTEM\",\"password\":\"correct-password\"}")) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                    .content(credentials))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    void disablingAnAlreadyLoggedInUserInvalidatesTheSession() throws Exception {
        AuthRepository.UserRow active = new AuthRepository.UserRow(5, "player",
                encoder.encode("correct-password"), true, false);
        AuthRepository.UserRow disabled = new AuthRepository.UserRow(5, "player",
                active.passwordHash(), false, false);
        when(users.findByUsername("player")).thenReturn(Optional.of(active));
        when(users.findById(5)).thenReturn(Optional.of(active), Optional.of(disabled));
        var first = mvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);
        String token = json.readTree(first.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/auth/login").session(session).header("X-CSRF-TOKEN", token)
                .contentType("application/json")
                .content("{\"username\":\"player\",\"password\":\"correct-password\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void nonAdminCannotReachAdminRoutes() throws Exception {
        AppPrincipal player = new AppPrincipal(8, "player", "hash", true);
        when(users.findById(8)).thenReturn(Optional.of(
                new AuthRepository.UserRow(8, "player", "hash", true, false)));
        mvc.perform(get("/api/admin/users").with(user(player)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
