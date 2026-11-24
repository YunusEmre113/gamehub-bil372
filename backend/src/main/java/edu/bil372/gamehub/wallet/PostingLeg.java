package edu.bil372.gamehub.wallet;

import java.math.BigDecimal;

/** One signed wallet movement: negative debits the wallet, positive credits it. */
public record PostingLeg(long walletId, BigDecimal amountDelta) {}
