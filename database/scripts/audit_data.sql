-- TASK-015 integrity audit. Read-only; run against the synthetic database only.
-- Output sections: row counts, requirement flags (R-12), and violation counts (0 = pass).

SELECT 'table_name' AS table_name, 'row_count' AS row_count FROM DUAL WHERE FALSE;
SELECT t.table_name, t.row_count FROM (
  SELECT 'users' AS table_name, COUNT(*) AS row_count FROM users
  UNION ALL SELECT 'publishers', COUNT(*) FROM publishers
  UNION ALL SELECT 'games', COUNT(*) FROM games
  UNION ALL SELECT 'genres', COUNT(*) FROM genres
  UNION ALL SELECT 'game_genres', COUNT(*) FROM game_genres
  UNION ALL SELECT 'game_purchases', COUNT(*) FROM game_purchases
  UNION ALL SELECT 'game_sessions', COUNT(*) FROM game_sessions
  UNION ALL SELECT 'item_types', COUNT(*) FROM item_types
  UNION ALL SELECT 'inventory_items', COUNT(*) FROM inventory_items
  UNION ALL SELECT 'market_listings', COUNT(*) FROM market_listings
  UNION ALL SELECT 'market_trades', COUNT(*) FROM market_trades
  UNION ALL SELECT 'wallets', COUNT(*) FROM wallets
  UNION ALL SELECT 'wallet_entries', COUNT(*) FROM wallet_entries
  UNION ALL SELECT 'platform_settings', COUNT(*) FROM platform_settings
) t;

SELECT 'requirement' AS requirement, 'status' AS status FROM DUAL WHERE FALSE;
SELECT 'game_sessions >= 250000' AS requirement,
       IF((SELECT COUNT(*) FROM game_sessions) >= 250000, 'OK', 'BELOW') AS status
UNION ALL SELECT 'wallet_entries >= 250000',
       IF((SELECT COUNT(*) FROM wallet_entries) >= 250000, 'OK', 'BELOW')
UNION ALL SELECT 'game_sessions >= 350000 (target)',
       IF((SELECT COUNT(*) FROM game_sessions) >= 350000, 'OK', 'BELOW')
UNION ALL SELECT 'purchases+sessions+listings+trades+entries >= 250000',
       IF((SELECT COUNT(*) FROM game_purchases) + (SELECT COUNT(*) FROM game_sessions)
        + (SELECT COUNT(*) FROM market_listings) + (SELECT COUNT(*) FROM market_trades)
        + (SELECT COUNT(*) FROM wallet_entries) >= 250000, 'OK', 'BELOW');

SELECT 'check_name' AS check_name, 'violations' AS violations FROM DUAL WHERE FALSE;
SELECT 'purchase_money_identity' AS check_name, COUNT(*) AS violations
  FROM game_purchases WHERE price_paid <> commission_amount + publisher_payout
UNION ALL SELECT 'purchase_commission_rounding', COUNT(*)
  FROM game_purchases WHERE commission_amount <> ROUND(price_paid * commission_rate / 100, 2)
UNION ALL SELECT 'trade_money_identity', COUNT(*)
  FROM market_trades WHERE price_paid <> commission_amount + seller_payout
UNION ALL SELECT 'trade_commission_rounding', COUNT(*)
  FROM market_trades WHERE commission_amount <> ROUND(price_paid * commission_rate / 100, 2)
UNION ALL SELECT 'trade_buyer_is_seller', COUNT(*)
  FROM market_trades t JOIN market_listings l ON l.listing_id = t.listing_id
  WHERE t.buyer_id = l.seller_id
UNION ALL SELECT 'trade_listing_not_sold', COUNT(*)
  FROM market_trades t JOIN market_listings l ON l.listing_id = t.listing_id
  WHERE l.status <> 'SOLD'
UNION ALL SELECT 'trade_price_differs_from_listing', COUNT(*)
  FROM market_trades t JOIN market_listings l ON l.listing_id = t.listing_id
  WHERE t.price_paid <> l.price OR t.commission_rate <> l.commission_rate_locked
UNION ALL SELECT 'sold_listing_without_trade', COUNT(*)
  FROM market_listings l LEFT JOIN market_trades t ON t.listing_id = l.listing_id
  WHERE l.status = 'SOLD' AND t.trade_id IS NULL
UNION ALL SELECT 'unsold_listing_with_trade', COUNT(*)
  FROM market_listings l JOIN market_trades t ON t.listing_id = l.listing_id
  WHERE l.status <> 'SOLD'
UNION ALL SELECT 'multiple_active_listings_per_item', COUNT(*) FROM (
    SELECT inventory_item_id FROM market_listings
    GROUP BY inventory_item_id HAVING SUM(status = 'ACTIVE') > 1) x
UNION ALL SELECT 'active_listing_seller_not_owner', COUNT(*)
  FROM market_listings l JOIN inventory_items i ON i.inventory_item_id = l.inventory_item_id
  WHERE l.status = 'ACTIVE' AND l.seller_id <> i.owner_user_id
UNION ALL SELECT 'item_owner_not_last_buyer', COUNT(*)
  FROM inventory_items i JOIN (
    SELECT l.inventory_item_id, t.buyer_id,
           ROW_NUMBER() OVER (PARTITION BY l.inventory_item_id
                              ORDER BY t.traded_at DESC, t.trade_id DESC) AS rn
    FROM market_trades t JOIN market_listings l ON l.listing_id = t.listing_id) x
    ON x.inventory_item_id = i.inventory_item_id AND x.rn = 1
  WHERE x.buyer_id <> i.owner_user_id
UNION ALL SELECT 'negative_wallet_balance', COUNT(*) FROM wallets WHERE balance < 0
UNION ALL SELECT 'wallet_balance_differs_from_ledger_sum', COUNT(*)
  FROM wallets w LEFT JOIN (
    SELECT wallet_id, SUM(amount_delta) AS s FROM wallet_entries GROUP BY wallet_id) e
    ON e.wallet_id = w.wallet_id
  WHERE w.balance <> COALESCE(e.s, 0)
UNION ALL SELECT 'purchase_ledger_not_3_legs_or_not_zero_sum', COUNT(*)
  FROM game_purchases p LEFT JOIN (
    SELECT game_purchase_id, COUNT(*) AS n, SUM(amount_delta) AS s
    FROM wallet_entries WHERE game_purchase_id IS NOT NULL GROUP BY game_purchase_id) e
    ON e.game_purchase_id = p.purchase_id
  WHERE e.n IS NULL OR e.n <> 3 OR e.s <> 0
UNION ALL SELECT 'trade_ledger_not_3_legs_or_not_zero_sum', COUNT(*)
  FROM market_trades t LEFT JOIN (
    SELECT market_trade_id, COUNT(*) AS n, SUM(amount_delta) AS s
    FROM wallet_entries WHERE market_trade_id IS NOT NULL GROUP BY market_trade_id) e
    ON e.market_trade_id = t.trade_id
  WHERE e.n IS NULL OR e.n <> 3 OR e.s <> 0
UNION ALL SELECT 'purchase_buyer_leg_not_minus_price', COUNT(*)
  FROM game_purchases p WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id
    WHERE e.game_purchase_id = p.purchase_id AND w.user_id = p.user_id) <> -p.price_paid
UNION ALL SELECT 'purchase_publisher_leg_not_payout', COUNT(*)
  FROM game_purchases p JOIN games g ON g.game_id = p.game_id WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id
    WHERE e.game_purchase_id = p.purchase_id AND w.publisher_id = g.publisher_id) <> p.publisher_payout
UNION ALL SELECT 'purchase_system_leg_not_commission', COUNT(*)
  FROM game_purchases p WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id JOIN users u ON u.user_id = w.user_id
    WHERE e.game_purchase_id = p.purchase_id AND u.username = 'SYSTEM') <> p.commission_amount
UNION ALL SELECT 'trade_buyer_leg_not_minus_price', COUNT(*)
  FROM market_trades t WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id
    WHERE e.market_trade_id = t.trade_id AND w.user_id = t.buyer_id) <> -t.price_paid
UNION ALL SELECT 'trade_seller_leg_not_payout', COUNT(*)
  FROM market_trades t JOIN market_listings l ON l.listing_id = t.listing_id WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id
    WHERE e.market_trade_id = t.trade_id AND w.user_id = l.seller_id) <> t.seller_payout
UNION ALL SELECT 'trade_system_leg_not_commission', COUNT(*)
  FROM market_trades t WHERE (
    SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e
    JOIN wallets w ON w.wallet_id = e.wallet_id JOIN users u ON u.user_id = w.user_id
    WHERE e.market_trade_id = t.trade_id AND u.username = 'SYSTEM') <> t.commission_amount
UNION ALL SELECT 'session_started_before_purchase', COUNT(*)
  FROM game_sessions s JOIN game_purchases p ON p.purchase_id = s.purchase_id
  WHERE s.started_at < p.purchased_at
UNION ALL SELECT 'session_ended_before_start', COUNT(*)
  FROM game_sessions WHERE ended_at IS NOT NULL AND ended_at < started_at
UNION ALL SELECT 'overlapping_sessions_same_purchase', COUNT(*)
  FROM game_sessions a JOIN game_sessions b
    ON a.purchase_id = b.purchase_id AND b.started_at > a.started_at
   AND b.started_at < COALESCE(a.ended_at, '9999-12-31')
UNION ALL SELECT 'multiple_open_sessions_per_purchase', COUNT(*) FROM (
    SELECT purchase_id FROM game_sessions
    GROUP BY purchase_id HAVING SUM(ended_at IS NULL) > 1) x
UNION ALL SELECT 'user_without_exactly_one_wallet', COUNT(*)
  FROM users u WHERE (SELECT COUNT(*) FROM wallets w WHERE w.user_id = u.user_id) <> 1
UNION ALL SELECT 'publisher_without_exactly_one_wallet', COUNT(*)
  FROM publishers p WHERE (SELECT COUNT(*) FROM wallets w WHERE w.publisher_id = p.publisher_id) <> 1
UNION ALL SELECT 'system_user_missing_or_login_enabled', IF(
    (SELECT COUNT(*) FROM users WHERE username = 'SYSTEM' AND login_enabled = FALSE) = 1, 0, 1)
UNION ALL SELECT 'orphan_wallet_entries_wallet', COUNT(*)
  FROM wallet_entries e LEFT JOIN wallets w ON w.wallet_id = e.wallet_id WHERE w.wallet_id IS NULL
UNION ALL SELECT 'orphan_sessions_purchase', COUNT(*)
  FROM game_sessions s LEFT JOIN game_purchases p ON p.purchase_id = s.purchase_id WHERE p.purchase_id IS NULL
UNION ALL SELECT 'orphan_purchases_game_or_user', COUNT(*)
  FROM game_purchases p LEFT JOIN games g ON g.game_id = p.game_id LEFT JOIN users u ON u.user_id = p.user_id
  WHERE g.game_id IS NULL OR u.user_id IS NULL
UNION ALL SELECT 'orphan_listings_item_or_seller', COUNT(*)
  FROM market_listings l LEFT JOIN inventory_items i ON i.inventory_item_id = l.inventory_item_id
  LEFT JOIN users u ON u.user_id = l.seller_id WHERE i.inventory_item_id IS NULL OR u.user_id IS NULL;
