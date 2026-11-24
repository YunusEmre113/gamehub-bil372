package edu.bil372.gamehub.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.bil372.gamehub.identity.AppPrincipal;
import edu.bil372.gamehub.identity.AuthRepository;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.WalletRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Route protection and request validation; business rules run against MySQL in AdminMySqlIntegrationTest. */
@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class AdminHttpTest {
    private static final AppPrincipal PLAYER = new AppPrincipal(8, "player", "hash", true);
    private static final AppPrincipal ADMIN = new AppPrincipal(1, "admin", "hash", true);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean AdminRepository adminRepository;

    @BeforeEach
    void accounts() {
        when(users.findById(8)).thenReturn(Optional.of(new AuthRepository.UserRow(8, "player", "hash", true, false)));
        when(users.findById(1)).thenReturn(Optional.of(new AuthRepository.UserRow(1, "admin", "hash", true, true)));
        when(rates.gameRate()).thenReturn(new BigDecimal("30.00"));
        when(rates.marketRate()).thenReturn(new BigDecimal("5.00"));
    }

    @Test
    void anonymousAndNonAdminAreRejected() throws Exception {
        mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/users").with(user(PLAYER)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(post("/api/admin/topups").with(user(PLAYER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"targetUserId\":\"8\",\"amount\":\"10.00\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/commissions/GAME").with(user(PLAYER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":\"0.00\"}"))
                .andExpect(status().isForbidden());
        verify(adminRepository, never()).updateSetting(any(), any());
        verify(adminRepository, never()).findUser(anyLong());
    }

    @Test
    void adminReadsCommissionsAsTwoDecimalStrings() throws Exception {
        mvc.perform(get("/api/admin/commissions").with(user(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameRate").value("30.00"))
                .andExpect(jsonPath("$.marketRate").value("5.00"));
    }

    @Test
    void invalidAdminInputIsValidationError() throws Exception {
        mvc.perform(post("/api/admin/topups").with(user(ADMIN)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"targetUserId\":\"8\",\"amount\":10}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.amount").exists());
        mvc.perform(post("/api/admin/topups").with(user(ADMIN)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"targetUserId\":\"8\",\"amount\":\"0.00\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.amount").exists());
        mvc.perform(patch("/api/admin/commissions/GAME").with(user(ADMIN)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":\"100.01\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.rate").exists());
        mvc.perform(patch("/api/admin/commissions/OTHER").with(user(ADMIN)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"rate\":\"10.00\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.kind").exists());
        mvc.perform(patch("/api/admin/users/8").with(user(ADMIN)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"loginEnabled\":\"no\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.loginEnabled").exists());
        verify(adminRepository, never()).updateSetting(any(), any());
        verify(adminRepository, never()).setLoginEnabled(anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }
}
