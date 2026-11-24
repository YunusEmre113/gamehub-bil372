package edu.bil372.gamehub.wallet;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Read side of the wallet API: only the caller's own wallet and ledger. */
@Service
public class WalletService {
    public record WalletView(String balance) {}

    public record WalletEntry(String entryId, String entryType, String amountDelta,
                              String marketTradeId, String gamePurchaseId, String createdAt) {}

    private final WalletRepository wallets;

    public WalletService(WalletRepository wallets) { this.wallets = wallets; }

    public WalletView view(long userId) {
        return new WalletView(ApiFormats.money(wallets.balanceForUser(userId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Cüzdan bulunamadı."))));
    }

    public PageResponse<WalletEntry> entries(long userId, PageParams params) {
        var items = wallets.entriesForUser(userId, params.size(), params.offset()).stream()
                .map(row -> new WalletEntry(ApiFormats.id(row.entryId()), row.entryType(),
                        ApiFormats.money(row.amountDelta()),
                        row.marketTradeId() == null ? null : ApiFormats.id(row.marketTradeId()),
                        row.gamePurchaseId() == null ? null : ApiFormats.id(row.gamePurchaseId()),
                        ApiFormats.instant(row.createdAt())))
                .toList();
        return new PageResponse<>(items, params.page(), params.size(), wallets.countEntriesForUser(userId));
    }
}
