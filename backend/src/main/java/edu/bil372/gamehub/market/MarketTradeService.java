package edu.bil372.gamehub.market;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionSnapshot;
import edu.bil372.gamehub.wallet.PostingLeg;
import edu.bil372.gamehub.wallet.PostingSource;
import edu.bil372.gamehub.wallet.WalletDirectory;
import edu.bil372.gamehub.wallet.WalletPosting;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fixed-price marketplace purchase. One transaction; lock order (D-17): inventory item, listing,
 * then buyer/seller/SYSTEM wallets in ascending id. Every rule is re-checked after the locks.
 */
@Service
public class MarketTradeService {
    public record TradeReceipt(String tradeId, String listingId, String inventoryItemId, String pricePaid,
                               String commissionRate, String commissionAmount, String sellerPayout,
                               String tradedAt) {}

    private final MarketRepository market;
    private final WalletPosting posting;
    private final WalletDirectory directory;

    public MarketTradeService(MarketRepository market, WalletPosting posting, WalletDirectory directory) {
        this.market = market;
        this.posting = posting;
        this.directory = directory;
    }

    @Transactional
    public TradeReceipt purchase(long buyerId, long listingId) {
        MarketRepository.ListingRow seen = market.findListing(listingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "İlan bulunamadı."));
        long owner = market.lockItemOwner(seen.inventoryItemId()).orElseThrow(
                () -> new IllegalStateException("Listing " + listingId + " references a missing item"));
        MarketRepository.ListingRow listing = market.lockListing(listingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "İlan bulunamadı."));
        if (!"ACTIVE".equals(listing.status()) || owner != listing.sellerId()) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_ACTIVE", "İlan artık aktif değil.");
        }
        if (listing.sellerId() == buyerId) {
            throw new ApiException(HttpStatus.CONFLICT, "CONFLICT", "Kendi ilanınızı satın alamazsınız.");
        }

        long buyerWallet = directory.userWalletId(buyerId);
        long sellerWallet = directory.userWalletId(listing.sellerId());
        long systemWallet = directory.systemWalletId();
        posting.lockWallets(List.of(buyerWallet, sellerWallet, systemWallet));

        CommissionSnapshot split = CommissionSnapshot.of(listing.price(), listing.commissionRateLocked());
        long tradeId = market.insertTrade(listingId, buyerId, split.price(), split.rate(),
                split.commission(), split.payout());
        posting.postLocked(PostingSource.marketTrade(tradeId), List.of(
                new PostingLeg(buyerWallet, split.price().negate()),
                new PostingLeg(sellerWallet, split.payout()),
                new PostingLeg(systemWallet, split.commission())));
        if (market.markSold(listingId) != 1
                || market.transferItem(listing.inventoryItemId(), listing.sellerId(), buyerId) != 1) {
            throw new IllegalStateException("Trade " + tradeId + " could not close the listing or move the item");
        }
        MarketRepository.TradeRow trade = market.findTrade(tradeId).orElseThrow();
        return new TradeReceipt(ApiFormats.id(trade.tradeId()), ApiFormats.id(trade.listingId()),
                ApiFormats.id(trade.inventoryItemId()), ApiFormats.money(trade.pricePaid()),
                ApiFormats.money(trade.commissionRate()), ApiFormats.money(trade.commissionAmount()),
                ApiFormats.money(trade.sellerPayout()), ApiFormats.instant(trade.tradedAt()));
    }
}
