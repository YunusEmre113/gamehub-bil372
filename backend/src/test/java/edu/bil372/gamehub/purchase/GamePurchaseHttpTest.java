package edu.bil372.gamehub.purchase;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.identity.AppPrincipal;
import edu.bil372.gamehub.identity.AuthRepository;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.WalletRepository;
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
class GamePurchaseHttpTest {
    private static final AppPrincipal PLAYER = new AppPrincipal(8, "player", "hash", true);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;
    @MockitoBean GamePurchaseService service;

    @BeforeEach
    void activePlayer() {
        when(users.findById(8)).thenReturn(Optional.of(new AuthRepository.UserRow(8, "player", "hash", true, false)));
    }

    @Test
    void purchaseNeedsLoginAndCsrf() throws Exception {
        mvc.perform(post("/api/games/7/purchase").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/games/7/purchase").with(user(PLAYER)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF"));
        verify(service, never()).purchase(anyLong(), anyLong());
    }

    @Test
    void purchaseUsesSessionUserAndReturnsReceipt() throws Exception {
        when(service.purchase(8, 7)).thenReturn(new GamePurchaseService.PurchaseReceipt(
                "55", "7", "19.99", "30.00", "6.00", "13.99", "2026-11-24T09:30:15.123456Z"));
        mvc.perform(post("/api/games/7/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseId").value("55"))
                .andExpect(jsonPath("$.pricePaid").value("19.99"))
                .andExpect(jsonPath("$.commissionAmount").value("6.00"))
                .andExpect(jsonPath("$.publisherPayout").value("13.99"));
        verify(service).purchase(8, 7);
    }

    @Test
    void invalidIdAndDomainErrorsUseSharedErrorBody() throws Exception {
        mvc.perform(post("/api/games/abc/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.gameId").exists());
        when(service.purchase(8, 7)).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "ALREADY_OWNED", "Bu oyuna zaten sahipsiniz."));
        mvc.perform(post("/api/games/7/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_OWNED"));
        when(service.purchase(8, 9)).thenThrow(
                new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_FUNDS", "Yetersiz bakiye."));
        mvc.perform(post("/api/games/9/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
    }
}
