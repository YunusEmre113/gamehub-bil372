package edu.bil372.gamehub.wallet;

/**
 * What caused a posting. {@code id} is the purchase id, trade id or the acting admin's user id
 * depending on {@code type}; it maps onto the matching wallet_entries source column.
 */
public record PostingSource(Type type, long id) {
    public enum Type { GAME_PURCHASE, MARKET_TRADE, DEMO_TOPUP }

    public static PostingSource gamePurchase(long purchaseId) {
        return new PostingSource(Type.GAME_PURCHASE, purchaseId);
    }

    public static PostingSource marketTrade(long tradeId) {
        return new PostingSource(Type.MARKET_TRADE, tradeId);
    }

    public static PostingSource demoTopup(long actorUserId) {
        return new PostingSource(Type.DEMO_TOPUP, actorUserId);
    }
}
