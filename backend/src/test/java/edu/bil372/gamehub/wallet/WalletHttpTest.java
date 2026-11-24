package edu.bil372.gamehub.wallet;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.bil372.gamehub.identity.AppPrincipal;
import edu.bil372.gamehub.identity.AuthRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class WalletHttpTest {
    private static final AppPrincipal PLAYER = new AppPrincipal(8, "player", "hash", true);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;

    @BeforeEach
    void activePlayer() {
        when(users.findById(8)).thenReturn(Optional.of(
                new AuthRepository.UserRow(8, "player", "hash", true, false)));
    }

    @Test
    void walletEndpointsRequireLogin() throws Exception {
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/wallet/entries")).andExpect(status().isUnauthorized());
    }

    @Test
    void balanceIsATwoDecimalStringOfTheCallersOwnWallet() throws Exception {
        when(wallets.balanceForUser(8)).thenReturn(Optional.of(new BigDecimal("30.01")));
        mvc.perform(get("/api/wallet").with(user(PLAYER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value("30.01"));
    }

    @Test
    void entriesAreSignedStringsInAPageEnvelopeWithUtcTimestamps() throws Exception {
        when(wallets.countEntriesForUser(8)).thenReturn(3L);
        when(wallets.entriesForUser(8, 2, 0)).thenReturn(List.of(
                new WalletRepository.EntryRow(12, "GAME_PURCHASE", new BigDecimal("-19.99"), null, 5L,
                        LocalDateTime.of(2026, 11, 24, 9, 30, 15, 123456000)),
                new WalletRepository.EntryRow(11, "DEMO_TOPUP", new BigDecimal("100.00"), null, null,
                        LocalDateTime.of(2026, 11, 24, 9, 0, 0))));
        mvc.perform(get("/api/wallet/entries?page=0&size=2").with(user(PLAYER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.items[0].entryId").value("12"))
                .andExpect(jsonPath("$.items[0].entryType").value("GAME_PURCHASE"))
                .andExpect(jsonPath("$.items[0].amountDelta").value("-19.99"))
                .andExpect(jsonPath("$.items[0].gamePurchaseId").value("5"))
                .andExpect(jsonPath("$.items[0].marketTradeId").doesNotExist())
                .andExpect(jsonPath("$.items[0].createdAt").value("2026-11-24T09:30:15.123456Z"))
                .andExpect(jsonPath("$.items[1].amountDelta").value("100.00"))
                .andExpect(jsonPath("$.items[1].createdAt").value("2026-11-24T09:00:00Z"));
    }

    @Test
    void entriesUseDefaultPagingAndRejectInvalidParameters() throws Exception {
        when(wallets.countEntriesForUser(8)).thenReturn(0L);
        when(wallets.entriesForUser(8, 20, 0)).thenReturn(List.of());
        mvc.perform(get("/api/wallet/entries").with(user(PLAYER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items").isEmpty());
        for (String query : List.of("size=0", "size=101", "page=-1", "page=abc", "size=1.5")) {
            mvc.perform(get("/api/wallet/entries?" + query).with(user(PLAYER)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }
}
