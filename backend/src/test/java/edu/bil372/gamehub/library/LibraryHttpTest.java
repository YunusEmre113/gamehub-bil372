package edu.bil372.gamehub.library;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.identity.AppPrincipal;
import edu.bil372.gamehub.identity.AuthRepository;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.WalletRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class LibraryHttpTest {
    private static final AppPrincipal PLAYER = new AppPrincipal(8, "player", "hash", true);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;
    @MockitoBean LibraryService service;

    @BeforeEach
    void activePlayer() {
        when(users.findById(8)).thenReturn(Optional.of(new AuthRepository.UserRow(8, "player", "hash", true, false)));
    }

    @Test
    void libraryNeedsLoginAndUsesSessionUser() throws Exception {
        mvc.perform(get("/api/library")).andExpect(status().isUnauthorized());
        when(service.library(8, new PageParams(0, 20))).thenReturn(new PageResponse<>(List.of(
                new LibraryService.LibraryGame("7", "Starfall", "55", "2026-11-24T09:30:15Z", 5400, "90")), 0, 20, 1));
        mvc.perform(get("/api/library").with(user(PLAYER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].gameId").value("7"))
                .andExpect(jsonPath("$.items[0].purchaseId").value("55"))
                .andExpect(jsonPath("$.items[0].totalPlaySeconds").value(5400))
                .andExpect(jsonPath("$.items[0].openSessionId").value("90"));
    }

    @Test
    void startAndStopNeedCsrfAndReturnPlaySession() throws Exception {
        mvc.perform(post("/api/games/7/sessions").with(user(PLAYER))).andExpect(status().isForbidden());
        verify(service, never()).start(anyLong(), anyLong());

        when(service.start(8, 7)).thenReturn(new LibraryService.PlaySession("90", "7", "2026-11-24T10:00:00Z", null, null));
        mvc.perform(post("/api/games/7/sessions").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").value("90"))
                .andExpect(jsonPath("$.endedAt").doesNotExist());

        when(service.stop(8, 90)).thenReturn(
                new LibraryService.PlaySession("90", "7", "2026-11-24T10:00:00Z", "2026-11-24T11:30:00Z", 5400L));
        mvc.perform(post("/api/sessions/90/stop").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSeconds").value(5400));
    }

    @Test
    void errorsUseSharedBody() throws Exception {
        when(service.start(8, 7)).thenThrow(new ApiException(HttpStatus.CONFLICT, "SESSION_ALREADY_OPEN", "x"));
        mvc.perform(post("/api/games/7/sessions").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SESSION_ALREADY_OPEN"));
        mvc.perform(post("/api/sessions/x/stop").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.sessionId").exists());
    }
}
