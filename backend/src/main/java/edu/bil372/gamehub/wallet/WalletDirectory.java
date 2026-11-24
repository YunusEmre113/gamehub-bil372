package edu.bil372.gamehub.wallet;

import org.springframework.stereotype.Service;

/** Wallet id lookups for other modules, so they never touch wallet SQL themselves. */
@Service
public class WalletDirectory {
    private final WalletRepository wallets;

    public WalletDirectory(WalletRepository wallets) { this.wallets = wallets; }

    public long userWalletId(long userId) {
        return wallets.walletIdForUser(userId).orElseThrow(
                () -> new IllegalStateException("User " + userId + " has no wallet"));
    }

    public long publisherWalletId(long publisherId) {
        return wallets.walletIdForPublisher(publisherId).orElseThrow(
                () -> new IllegalStateException("Publisher " + publisherId + " has no wallet"));
    }

    /**
     * Newest ledger entry of a wallet. Call it inside the transaction that locked the wallet and just posted,
     * so the newest entry is the one written by that posting (used for the admin top-up receipt).
     */
    public long lastEntryId(long walletId) {
        return wallets.lastEntryId(walletId).orElseThrow(
                () -> new IllegalStateException("Wallet " + walletId + " has no entries"));
    }

    /** Platform (commission) wallet of the SYSTEM account (D-20). */
    public long systemWalletId() {
        return wallets.systemWalletId().orElseThrow(
                () -> new IllegalStateException("SYSTEM wallet is missing; run database/seed/demo_seed.sql"));
    }
}
