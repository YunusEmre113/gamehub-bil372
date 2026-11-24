package edu.bil372.gamehub.wallet;

import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Wallet primitive (docs/interfaces.md §3, D-16/D-17). Joins the caller's transaction and never
 * commits on its own: callers {@link #lockWallets lock} the wallets in ascending id order, write
 * their purchase/trade record, then {@link #postLocked post} the signed legs.
 */
@Service
public class WalletPosting {
    private static final BigDecimal MAX_BALANCE = new BigDecimal("9999999999.99");
    private static final BigDecimal MIN_TOPUP = new BigDecimal("0.01");
    private static final Object LOCKED_KEY = new Object();

    private final WalletRepository wallets;

    public WalletPosting(WalletRepository wallets) { this.wallets = wallets; }

    /**
     * Locks every wallet row (distinct ids, ascending, one single-PK {@code SELECT ... FOR UPDATE}
     * each) and returns the locked balances in lock order.
     */
    public Map<Long, BigDecimal> lockWallets(Collection<Long> walletIds) {
        requireTransaction();
        if (walletIds == null || walletIds.isEmpty()) {
            throw new IllegalArgumentException("walletIds must not be empty");
        }
        Map<Long, BigDecimal> locked = lockedBalances();
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (long walletId : new TreeSet<>(walletIds)) {
            BigDecimal balance = wallets.lockBalance(walletId).orElseThrow(
                    () -> new IllegalStateException("Wallet " + walletId + " does not exist"));
            locked.put(walletId, balance);
            result.put(walletId, balance);
        }
        return result;
    }

    /**
     * Validates the legs against the already locked balances, then writes one ledger entry and the
     * new balance per leg. Nothing is written when any rule fails.
     */
    public void postLocked(PostingSource source, List<PostingLeg> legs) {
        requireTransaction();
        validateShape(source, legs);
        Map<Long, BigDecimal> locked = lockedBalances();
        Map<Long, BigDecimal> newBalances = new HashMap<>();
        for (PostingLeg leg : legs) {
            BigDecimal current = locked.get(leg.walletId());
            if (current == null) {
                throw new IllegalStateException("Wallet " + leg.walletId() + " was not locked first");
            }
            BigDecimal next = current.add(leg.amountDelta());
            if (next.signum() < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_FUNDS", "Yetersiz bakiye.");
            }
            if (next.compareTo(MAX_BALANCE) > 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Bakiye üst sınırı aşılır.");
            }
            newBalances.put(leg.walletId(), next);
        }
        List<PostingLeg> ordered = new ArrayList<>(legs);
        ordered.sort(Comparator.comparingLong(PostingLeg::walletId));
        for (PostingLeg leg : ordered) {
            wallets.insertEntry(leg.walletId(), source.type().name(), leg.amountDelta(),
                    source.type() == PostingSource.Type.MARKET_TRADE ? source.id() : null,
                    source.type() == PostingSource.Type.GAME_PURCHASE ? source.id() : null,
                    source.type() == PostingSource.Type.DEMO_TOPUP ? source.id() : null);
            BigDecimal next = newBalances.get(leg.walletId());
            if (wallets.updateBalance(leg.walletId(), next) != 1) {
                throw new IllegalStateException("Wallet " + leg.walletId() + " update failed");
            }
            locked.put(leg.walletId(), next);
        }
    }

    /** Structural rules independent of balances; violations are programming errors. */
    static void validateShape(PostingSource source, List<PostingLeg> legs) {
        if (source == null || source.type() == null || source.id() <= 0) {
            throw new IllegalArgumentException("A posting needs a source with a positive id");
        }
        if (legs == null || legs.isEmpty()) {
            throw new IllegalArgumentException("A posting needs at least one leg");
        }
        Set<Long> seen = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (PostingLeg leg : legs) {
            if (leg == null || leg.walletId() <= 0 || leg.amountDelta() == null
                    || leg.amountDelta().stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException(
                        "Each leg needs a wallet id and an amount with at most 2 decimals");
            }
            if (!seen.add(leg.walletId())) {
                throw new IllegalArgumentException("A wallet may appear only once per posting");
            }
            sum = sum.add(leg.amountDelta());
        }
        switch (source.type()) {
            case GAME_PURCHASE, MARKET_TRADE -> {
                if (legs.size() != 3) {
                    throw new IllegalArgumentException("A purchase/trade posts exactly 3 legs");
                }
                if (sum.signum() != 0) {
                    throw new IllegalArgumentException("Purchase/trade legs must sum to zero");
                }
            }
            case DEMO_TOPUP -> {
                if (legs.size() != 1 || legs.get(0).amountDelta().compareTo(MIN_TOPUP) < 0) {
                    throw new IllegalArgumentException("A demo top-up is a single positive leg");
                }
            }
        }
    }

    private static void requireTransaction() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("WalletPosting must run inside the caller's transaction");
        }
    }

    /** Locked balances are tracked per transaction and dropped when it completes. */
    @SuppressWarnings("unchecked")
    private static Map<Long, BigDecimal> lockedBalances() {
        Map<Long, BigDecimal> locked =
                (Map<Long, BigDecimal>) TransactionSynchronizationManager.getResource(LOCKED_KEY);
        if (locked == null) {
            locked = new HashMap<>();
            TransactionSynchronizationManager.bindResource(LOCKED_KEY, locked);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    TransactionSynchronizationManager.unbindResourceIfPossible(LOCKED_KEY);
                }
            });
        }
        return locked;
    }
}
