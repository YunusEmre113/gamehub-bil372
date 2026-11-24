package edu.bil372.gamehub.market;

import static org.mockito.ArgumentMatchers.any;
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

import edu.bil372.gamehub.identity.AppPrincipal;
import edu.bil372.gamehub.identity.AuthRepository;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.WalletRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
class MarketHttpTest {
    private static final AppPrincipal PLAYER = new AppPrincipal(8, "player", "hash", true);
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 11, 24, 9, 30, 15, 123456000);

    @Autowired MockMvc mvc;
    @MockitoBean AuthRepository users;
    @MockitoBean WalletRepository wallets;
    @MockitoBean CommissionRates rates;
    @MockitoBean MarketRepository market;
    @MockitoBean edu.bil372.gamehub.catalog.CatalogRepository catalog;
    @MockitoBean edu.bil372.gamehub.purchase.GamePurchaseRepository purchases;
    @MockitoBean edu.bil372.gamehub.library.LibraryRepository libraryRepository;
    @MockitoBean edu.bil372.gamehub.publisher.PublisherRepository publisherRepository;
    @MockitoBean edu.bil372.gamehub.admin.AdminRepository adminRepository;

    @BeforeEach
    void activePlayer() {
        when(users.findById(8)).thenReturn(Optional.of(
                new AuthRepository.UserRow(8, "player", "hash", true, false)));
        when(rates.marketRate()).thenReturn(new BigDecimal("5.00"));
    }

    private static MarketRepository.ListingRow listing(long id, String status, LocalDateTime closedAt) {
        return new MarketRepository.ListingRow(id, 101, "Vanguard Helmet", 7, 8, new BigDecimal("12.50"),
                new BigDecimal("5.00"), status, T0, closedAt);
    }

    @Test
    void inventoryRequiresLoginAndReturnsOnlyStringIds() throws Exception {
        mvc.perform(get("/api/inventory")).andExpect(status().isUnauthorized());
        when(market.countInventory(8)).thenReturn(1L);
        when(market.inventoryForOwner(8, 20, 0)).thenReturn(List.of(
                new MarketRepository.InventoryRow(101, 3, 7, "Vanguard Helmet", null, T0)));
        mvc.perform(get("/api/inventory").with(user(PLAYER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].inventoryItemId").value("101"))
                .andExpect(jsonPath("$.items[0].gameId").value("7"))
                .andExpect(jsonPath("$.items[0].acquiredAt").value("2026-11-24T09:30:15.123456Z"));
    }

    @Test
    void activeListingsArePublicAndPaged() throws Exception {
        when(market.countActiveListings(null)).thenReturn(1L);
        when(market.activeListings(null, 20, 0)).thenReturn(List.of(listing(5, "ACTIVE", null)));
        mvc.perform(get("/api/market/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].listingId").value("5"))
                .andExpect(jsonPath("$.items[0].price").value("12.50"))
                .andExpect(jsonPath("$.items[0].commissionRateLocked").value("5.00"))
                .andExpect(jsonPath("$.items[0].closedAt").doesNotExist());
        mvc.perform(get("/api/market/listings?gameId=abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/market/listings?size=101")).andExpect(status().isBadRequest());
    }

    @Test
    void createListingLocksRateAndReturns201() throws Exception {
        when(market.lockItemOwner(101)).thenReturn(Optional.of(8L));
        when(market.lockActiveListingId(101)).thenReturn(Optional.empty());
        when(market.insertListing(101, 8, new BigDecimal("12.50"), new BigDecimal("5.00"))).thenReturn(5L);
        when(market.findListing(5)).thenReturn(Optional.of(listing(5, "ACTIVE", null)));
        mvc.perform(post("/api/market/listings").with(user(PLAYER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inventoryItemId\":\"101\",\"price\":\"12.50\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listingId").value("5"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.sellerId").value("8"));
    }

    @Test
    void createListingRejectsInvalidPricesAndIds() throws Exception {
        for (String body : List.of(
                "{\"inventoryItemId\":\"101\",\"price\":12.5}",
                "{\"inventoryItemId\":\"101\",\"price\":\"12.5\"}",
                "{\"inventoryItemId\":\"101\",\"price\":\"0.00\"}",
                "{\"inventoryItemId\":\"101\",\"price\":\"-1.00\"}",
                "{\"inventoryItemId\":\"101\",\"price\":\"10000000000.00\"}",
                "{\"inventoryItemId\":\"101\",\"price\":\"1,50\"}",
                "{\"inventoryItemId\":\"101\"}",
                "{\"inventoryItemId\":101,\"price\":\"1.00\"}",
                "{\"inventoryItemId\":\"abc\",\"price\":\"1.00\"}")) {
            mvc.perform(post("/api/market/listings").with(user(PLAYER)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        verify(market, never()).lockItemOwner(anyLong());
    }

    @Test
    void maximumPriceIsAccepted() throws Exception {
        when(market.lockItemOwner(101)).thenReturn(Optional.of(8L));
        when(market.lockActiveListingId(101)).thenReturn(Optional.empty());
        when(market.insertListing(anyLong(), anyLong(), any(), any())).thenReturn(5L);
        when(market.findListing(5)).thenReturn(Optional.of(listing(5, "ACTIVE", null)));
        mvc.perform(post("/api/market/listings").with(user(PLAYER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inventoryItemId\":\"101\",\"price\":\"9999999999.99\"}"))
                .andExpect(status().isCreated());
        verify(market).insertListing(101, 8, new BigDecimal("9999999999.99"), new BigDecimal("5.00"));
    }

    @Test
    void foreignOrMissingItemIs404AndExistingActiveListingIs409() throws Exception {
        when(market.lockItemOwner(101)).thenReturn(Optional.of(99L));
        when(market.lockItemOwner(102)).thenReturn(Optional.of(8L));
        when(market.lockActiveListingId(102)).thenReturn(Optional.of(4L));
        for (String id : List.of("101", "103")) {
            mvc.perform(post("/api/market/listings").with(user(PLAYER)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"inventoryItemId\":\"" + id + "\",\"price\":\"1.00\"}"))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        }
        mvc.perform(post("/api/market/listings").with(user(PLAYER)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inventoryItemId\":\"102\",\"price\":\"1.00\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
        verify(market, never()).insertListing(anyLong(), anyLong(), any(), any());
    }

    @Test
    void cancelRulesAreEnforced() throws Exception {
        when(market.findListing(5)).thenReturn(Optional.of(listing(5, "ACTIVE", null)));
        when(market.lockListing(5)).thenReturn(Optional.of(listing(5, "ACTIVE", null)));
        when(market.markCancelled(5)).thenReturn(1);
        mvc.perform(post("/api/market/listings/5/cancel").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isNoContent());

        when(market.findListing(6)).thenReturn(Optional.of(listing(6, "SOLD", T0)));
        when(market.lockListing(6)).thenReturn(Optional.of(listing(6, "SOLD", T0)));
        mvc.perform(post("/api/market/listings/6/cancel").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LISTING_NOT_ACTIVE"));

        var foreign = new MarketRepository.ListingRow(7, 101, "x", 7, 99, new BigDecimal("1.00"),
                new BigDecimal("5.00"), "ACTIVE", T0, null);
        when(market.findListing(7)).thenReturn(Optional.of(foreign));
        when(market.lockListing(7)).thenReturn(Optional.of(foreign));
        mvc.perform(post("/api/market/listings/7/cancel").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mvc.perform(post("/api/market/listings/8/cancel").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/market/listings/5/cancel").with(user(PLAYER)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF"));
    }

    @Test
    void purchaseRequiresLoginCsrfAndAValidListingId() throws Exception {
        mvc.perform(post("/api/market/listings/5/purchase").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/market/listings/5/purchase").with(user(PLAYER)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("INVALID_CSRF"));
        mvc.perform(post("/api/market/listings/abc/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/market/listings/99/purchase").with(user(PLAYER)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void mutatingEndpointsRequireLogin() throws Exception {
        mvc.perform(post("/api/market/listings").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inventoryItemId\":\"1\",\"price\":\"1.00\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/market/listings/5/cancel").with(csrf())).andExpect(status().isUnauthorized());
    }
}
