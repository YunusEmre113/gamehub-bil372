package edu.bil372.gamehub.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.bil372.gamehub.identity.AuthRepository;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.WalletRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration")
@AutoConfigureMockMvc
class CatalogHttpTest {
    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean edu.bil372.gamehub.market.MarketRepository market;
    @MockitoBean CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;

    private static CatalogRepository.GameRow game(long id) {
        return new CatalogRepository.GameRow(id, "Starfall", new BigDecimal("49.90"), "Nebula Works",
                null, "ACTIVE", "Uzay macerası");
    }

    @Test
    void gameListIsPublicPagedWithStringIdsAndMoney() throws Exception {
        when(catalog.countActiveGames(null, null)).thenReturn(41L);
        when(catalog.activeGames(null, null, 20, 20)).thenReturn(List.of(game(7)));
        mvc.perform(get("/api/games").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(41))
                .andExpect(jsonPath("$.items[0].gameId").value("7"))
                .andExpect(jsonPath("$.items[0].price").value("49.90"))
                .andExpect(jsonPath("$.items[0].publisherName").value("Nebula Works"))
                .andExpect(jsonPath("$.items[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$.items[0].description").doesNotExist());
    }

    @Test
    void searchIsTrimmedAndGenreFilterIsParsed() throws Exception {
        when(catalog.countActiveGames("star", 3L)).thenReturn(0L);
        when(catalog.activeGames("star", 3L, 5, 0)).thenReturn(List.of());
        mvc.perform(get("/api/games").param("q", "  star ").param("genreId", "3").param("size", "5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
        verify(catalog).activeGames("star", 3L, 5, 0);
    }

    @Test
    void invalidListParametersReturnValidationError() throws Exception {
        mvc.perform(get("/api/games").param("q", "x".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.q").exists());
        mvc.perform(get("/api/games").param("genreId", "abc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.genreId").exists());
        mvc.perform(get("/api/games").param("size", "101"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.size").exists());
        verify(catalog, never()).activeGames(any(), any(), anyInt(), anyLong());
    }

    @Test
    void detailIncludesGenresAndDescription() throws Exception {
        when(catalog.activeGame(7)).thenReturn(Optional.of(game(7)));
        when(catalog.genresOfGame(7)).thenReturn(List.of(
                new CatalogRepository.GenreRow(2, "RPG"), new CatalogRepository.GenreRow(5, "Uzay")));
        mvc.perform(get("/api/games/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gameId").value("7"))
                .andExpect(jsonPath("$.description").value("Uzay macerası"))
                .andExpect(jsonPath("$.genres[0].genreId").value("2"))
                .andExpect(jsonPath("$.genres[1].name").value("Uzay"));
    }

    @Test
    void missingOrInactiveGameIsNotFoundAndBadIdIsRejected() throws Exception {
        when(catalog.activeGame(9)).thenReturn(Optional.empty());
        mvc.perform(get("/api/games/9"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/games/0")).andExpect(status().isBadRequest());
    }

    @Test
    void genresArePublic() throws Exception {
        when(catalog.allGenres()).thenReturn(List.of(new CatalogRepository.GenreRow(1, "Aksiyon")));
        mvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].genreId").value("1"))
                .andExpect(jsonPath("$.items[0].name").value("Aksiyon"));
    }

    @Test
    void likeWildcardsAreEscaped() {
        assertEquals("50\\%\\_off\\\\", CatalogRepository.escapeLike("50%_off\\"));
    }
}
