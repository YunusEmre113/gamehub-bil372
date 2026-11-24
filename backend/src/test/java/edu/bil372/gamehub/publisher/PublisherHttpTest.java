package edu.bil372.gamehub.publisher;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class PublisherHttpTest {
    private static final AppPrincipal OWNER = new AppPrincipal(8, "owner", "hash", true);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;

    @BeforeEach
    void owner() {
        when(users.findById(8)).thenReturn(Optional.of(new AuthRepository.UserRow(8, "owner", "hash", true, false)));
        when(users.ownsPublisher(8, 3)).thenReturn(true);
        when(users.ownsPublisher(8, 4)).thenReturn(false);
    }

    @Test
    void mineNeedsLoginAndListsOwnPublishers() throws Exception {
        mvc.perform(get("/api/publishers/mine")).andExpect(status().isUnauthorized());
        when(publisherRepository.ownedBy(8)).thenReturn(List.of(new PublisherRepository.PublisherRow(3, "Nebula", "ACTIVE")));
        mvc.perform(get("/api/publishers/mine").with(user(OWNER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].publisherId").value("3"))
                .andExpect(jsonPath("$.items[0].name").value("Nebula"));
    }

    @Test
    void foreignPublisherIsNotFoundForEveryEndpoint() throws Exception {
        mvc.perform(get("/api/publishers/4/games").with(user(OWNER))).andExpect(status().isNotFound());
        mvc.perform(get("/api/publishers/4/stats").with(user(OWNER))).andExpect(status().isNotFound());
        mvc.perform(post("/api/publishers/4/games").with(user(OWNER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"price\":\"1.00\",\"genreIds\":[]}"))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/publishers/4/games/9").with(user(OWNER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"price\":\"2.00\"}"))
                .andExpect(status().isNotFound());
        verify(publisherRepository, never()).insertGame(anyLong(), any(), any(), any(), any());
        verify(publisherRepository, never()).games(anyLong(), anyInt(), anyLong());
    }

    @Test
    void createValidatesFieldsBeforeWriting() throws Exception {
        String[] bad = {
                "{\"title\":\"X\",\"price\":1.0,\"genreIds\":[]}",
                "{\"title\":\"\",\"price\":\"1.00\",\"genreIds\":[]}",
                "{\"title\":\"X\",\"price\":\"1.00\"}",
                "{\"title\":\"X\",\"price\":\"1.00\",\"genreIds\":[],\"status\":\"ACTIVE\"}",
                "{\"title\":\"X\",\"price\":\"1.00\",\"genreIds\":[],\"coverUrl\":\"javascript:alert(1)\"}",
                "{\"title\":\"X\",\"price\":\"1.00\",\"genreIds\":[5]}",
        };
        for (String body : bad) {
            mvc.perform(post("/api/publishers/3/games").with(user(OWNER)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        verify(publisherRepository, never()).insertGame(anyLong(), any(), any(), any(), any());
    }

    @Test
    void emptyPatchIsRejected() throws Exception {
        mvc.perform(patch("/api/publishers/3/games/9").with(user(OWNER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/publishers/3/games/9").with(user(OWNER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELETED\"}"))
                .andExpect(status().isBadRequest());
    }
}
