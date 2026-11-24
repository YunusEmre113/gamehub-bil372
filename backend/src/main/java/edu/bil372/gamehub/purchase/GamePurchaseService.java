package edu.bil372.gamehub.purchase;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.CommissionSnapshot;
import edu.bil372.gamehub.wallet.PostingLeg;
import edu.bil372.gamehub.wallet.PostingSource;
import edu.bil372.gamehub.wallet.WalletDirectory;
import edu.bil372.gamehub.wallet.WalletPosting;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Game licence purchase (TASK-008). One transaction; lock order (D-17): game row, then the buyer,
 * publisher and SYSTEM wallets in ascending id. Price and rate come from the server, never the client.
 * Any failure (insufficient funds, duplicate licence) rolls back the purchase row and every ledger leg.
 */
@Service
public class GamePurchaseService {
    public record PurchaseReceipt(String purchaseId, String gameId, String pricePaid, String commissionRate,
                                  String commissionAmount, String publisherPayout, String purchasedAt) {}

    private final GamePurchaseRepository purchases;
    private final WalletPosting posting;
    private final WalletDirectory directory;
    private final CommissionRates rates;

    public GamePurchaseService(GamePurchaseRepository purchases, WalletPosting posting,
                               WalletDirectory directory, CommissionRates rates) {
        this.purchases = purchases;
        this.posting = posting;
        this.directory = directory;
        this.rates = rates;
    }

    @Transactional
    public PurchaseReceipt purchase(long buyerId, long gameId) {
        GamePurchaseRepository.LockedGame game = purchases.lockGame(gameId)
                .filter(row -> "ACTIVE".equals(row.status()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oyun bulunamadı."));
        if (purchases.owns(buyerId, gameId)) throw alreadyOwned();

        long buyerWallet = directory.userWalletId(buyerId);
        long publisherWallet = directory.publisherWalletId(game.publisherId());
        long systemWallet = directory.systemWalletId();
        posting.lockWallets(List.of(buyerWallet, publisherWallet, systemWallet));

        CommissionSnapshot split = CommissionSnapshot.of(game.price(), rates.gameRate());
        long purchaseId;
        try {
            purchaseId = purchases.insertPurchase(buyerId, gameId, split.price(), split.rate(),
                    split.commission(), split.payout());
        } catch (DuplicateKeyException exception) {
            throw alreadyOwned();
        }
        posting.postLocked(PostingSource.gamePurchase(purchaseId), List.of(
                new PostingLeg(buyerWallet, split.price().negate()),
                new PostingLeg(publisherWallet, split.payout()),
                new PostingLeg(systemWallet, split.commission())));

        GamePurchaseRepository.PurchaseRow row = purchases.findPurchase(purchaseId).orElseThrow();
        return new PurchaseReceipt(ApiFormats.id(row.purchaseId()), ApiFormats.id(row.gameId()),
                ApiFormats.money(row.pricePaid()), ApiFormats.money(row.commissionRate()),
                ApiFormats.money(row.commissionAmount()), ApiFormats.money(row.publisherPayout()),
                ApiFormats.instant(row.purchasedAt()));
    }

    private static ApiException alreadyOwned() {
        return new ApiException(HttpStatus.CONFLICT, "ALREADY_OWNED", "Bu oyuna zaten sahipsiniz.");
    }
}
