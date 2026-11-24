package edu.bil372.gamehub.wallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class WalletPostingRulesTest {
    private static BigDecimal bd(String value) { return new BigDecimal(value); }

    private static PostingLeg leg(long walletId, String amount) {
        return new PostingLeg(walletId, bd(amount));
    }

    private final WalletRepository repository = mock(WalletRepository.class);
    private final WalletPosting posting = new WalletPosting(repository);

    @BeforeEach
    void fakeCallerTransaction() {
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
    }

    @AfterEach
    void endFakeTransaction() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
        TransactionSynchronizationManager.clear();
        // The fake transaction never completes, so drop the per-transaction lock bookkeeping here.
        new java.util.ArrayList<>(TransactionSynchronizationManager.getResourceMap().keySet())
                .forEach(TransactionSynchronizationManager::unbindResourceIfPossible);
    }

    @Test
    void locksDistinctWalletsInAscendingOrderEvenWhenRequestedOutOfOrder() {
        when(repository.lockBalance(anyLong())).thenReturn(Optional.of(bd("5.00")));
        var locked = posting.lockWallets(List.of(30L, 10L, 20L, 10L));
        assertEquals(List.of(10L, 20L, 30L), List.copyOf(locked.keySet()));
        InOrder order = inOrder(repository);
        order.verify(repository).lockBalance(10L);
        order.verify(repository).lockBalance(20L);
        order.verify(repository).lockBalance(30L);
        verify(repository, org.mockito.Mockito.times(3)).lockBalance(anyLong());
    }

    @Test
    void postingToAWalletThatWasNotLockedFirstIsRejected() {
        assertThrows(IllegalStateException.class, () -> posting.postLocked(
                PostingSource.gamePurchase(1), List.of(leg(1, "-5.00"), leg(2, "3.00"), leg(3, "2.00"))));
        verify(repository, never()).insertEntry(anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void insufficientFundsWritesNothingAtAll() {
        when(repository.lockBalance(1L)).thenReturn(Optional.of(bd("4.99")));
        when(repository.lockBalance(2L)).thenReturn(Optional.of(bd("0.00")));
        when(repository.lockBalance(3L)).thenReturn(Optional.of(bd("0.00")));
        posting.lockWallets(Set.of(1L, 2L, 3L));
        ApiException error = assertThrows(ApiException.class, () -> posting.postLocked(
                PostingSource.gamePurchase(9), List.of(leg(1, "-5.00"), leg(2, "3.50"), leg(3, "1.50"))));
        assertEquals("INSUFFICIENT_FUNDS", error.code());
        assertEquals(409, error.status().value());
        verify(repository, never()).insertEntry(anyLong(), any(), any(), any(), any(), any());
        verify(repository, never()).updateBalance(anyLong(), any());
    }

    @Test
    void exactBalanceMayBeSpentDownToZero() {
        when(repository.lockBalance(1L)).thenReturn(Optional.of(bd("5.00")));
        when(repository.lockBalance(2L)).thenReturn(Optional.of(bd("0.00")));
        when(repository.lockBalance(3L)).thenReturn(Optional.of(bd("0.00")));
        when(repository.updateBalance(anyLong(), any())).thenReturn(1);
        posting.lockWallets(Set.of(1L, 2L, 3L));
        posting.postLocked(PostingSource.marketTrade(4),
                List.of(leg(1, "-5.00"), leg(2, "3.50"), leg(3, "1.50")));
        verify(repository).updateBalance(1L, bd("0.00"));
        verify(repository).insertEntry(2L, "MARKET_TRADE", bd("3.50"), 4L, null, null);
    }

    @Test
    void balanceCapOfTheDecimalColumnIsEnforced() {
        when(repository.lockBalance(1L)).thenReturn(Optional.of(bd("9999999999.99")));
        posting.lockWallets(Set.of(1L));
        ApiException error = assertThrows(ApiException.class, () -> posting.postLocked(
                PostingSource.demoTopup(7), List.of(leg(1, "0.01"))));
        assertEquals("VALIDATION_ERROR", error.code());
        verify(repository, never()).insertEntry(anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void postingOutsideATransactionIsRejected() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
        assertThrows(IllegalStateException.class, () -> posting.lockWallets(List.of(1L)));
        assertThrows(IllegalStateException.class, () -> posting.postLocked(
                PostingSource.demoTopup(7), List.of(leg(1, "1.00"))));
    }

    @Test
    void purchaseAndTradeNeedExactlyThreeDistinctLegsSummingToZero() {
        for (PostingSource source : List.of(PostingSource.gamePurchase(1), PostingSource.marketTrade(1))) {
            assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                    source, List.of(leg(1, "-5.00"), leg(2, "5.00"))));
            assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                    source, List.of(leg(1, "-5.00"), leg(2, "3.00"), leg(3, "1.99"))));
            assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                    source, List.of(leg(1, "-5.00"), leg(1, "3.00"), leg(3, "2.00"))));
            assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                    source, List.of(leg(1, "-5.00"), leg(2, "3.00"), leg(3, "1.00"), leg(4, "1.00"))));
            WalletPosting.validateShape(source, List.of(leg(1, "-5.00"), leg(2, "3.00"), leg(3, "2.00")));
        }
    }

    @Test
    void freeGameStillPostsThreeZeroLegs() {
        WalletPosting.validateShape(PostingSource.gamePurchase(1),
                List.of(leg(1, "0.00"), leg(2, "0.00"), leg(3, "0.00")));
    }

    @Test
    void topUpIsOneStrictlyPositiveLegWithAnActor() {
        WalletPosting.validateShape(PostingSource.demoTopup(1), List.of(leg(5, "0.01")));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(leg(5, "0.00"))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(leg(5, "-1.00"))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(leg(5, "1.00"), leg(6, "1.00"))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(0), List.of(leg(5, "1.00"))));
    }

    @Test
    void malformedLegsAndSourcesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(null, List.of(leg(1, "1.00"))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(PostingSource.demoTopup(1), null));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(PostingSource.demoTopup(1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(leg(1, "1.005"))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(new PostingLeg(1, null))));
        assertThrows(IllegalArgumentException.class, () -> WalletPosting.validateShape(
                PostingSource.demoTopup(1), List.of(leg(0, "1.00"))));
    }
}
