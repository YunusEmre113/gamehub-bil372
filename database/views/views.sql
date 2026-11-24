-- TASK-014: reporting views. Apply to an ISOLATED schema only (never `gamehub` / test DB without approval):
--   mysql --defaults-extra-file=database/scripts/synth.cnf gamehub_synth < database/views/views.sql
-- Uses CREATE OR REPLACE VIEW (re-runnable, creates no tables, changes no data).
-- No view exposes users.email or users.password_hash.

-- V1: per-game sales summary (games sold, gross revenue, platform commission, publisher payout).
CREATE OR REPLACE SQL SECURITY DEFINER VIEW v_game_sales_summary AS
SELECT g.game_id,
       g.title,
       p.publisher_id,
       p.name                               AS publisher_name,
       g.price                              AS list_price,
       COUNT(gp.purchase_id)                AS purchases,
       COALESCE(SUM(gp.price_paid), 0.00)        AS gross_revenue,
       COALESCE(SUM(gp.commission_amount), 0.00) AS platform_commission,
       COALESCE(SUM(gp.publisher_payout), 0.00)  AS publisher_payout,
       MAX(gp.purchased_at)                 AS last_purchase_at
FROM games g
JOIN publishers p ON p.publisher_id = g.publisher_id
LEFT JOIN game_purchases gp ON gp.game_id = g.game_id
GROUP BY g.game_id, g.title, p.publisher_id, p.name, g.price;

-- V2: market trade history (who bought which item copy from whom, at what price/commission).
CREATE OR REPLACE SQL SECURITY DEFINER VIEW v_market_trade_history AS
SELECT t.trade_id,
       t.traded_at,
       g.game_id,
       g.title                AS game_title,
       it.name                AS item_name,
       it.rarity,
       l.listing_id,
       l.inventory_item_id,
       seller.username        AS seller_username,
       buyer.username         AS buyer_username,
       t.price_paid,
       t.commission_rate,
       t.commission_amount,
       t.seller_payout
FROM market_trades t
JOIN market_listings l   ON l.listing_id = t.listing_id
JOIN inventory_items ii  ON ii.inventory_item_id = l.inventory_item_id
JOIN item_types it       ON it.item_type_id = ii.item_type_id
JOIN games g             ON g.game_id = it.game_id
JOIN users seller        ON seller.user_id = l.seller_id
JOIN users buyer         ON buyer.user_id = t.buyer_id;

-- V3: wallet reconciliation (stored balance vs. sum of ledger entries; difference must be 0.00).
CREATE OR REPLACE SQL SECURITY DEFINER VIEW v_wallet_reconciliation AS
SELECT w.wallet_id,
       CASE WHEN w.user_id IS NOT NULL THEN 'USER' ELSE 'PUBLISHER' END AS owner_kind,
       COALESCE(u.username, pb.name)        AS owner_name,
       w.balance,
       COALESCE(SUM(we.amount_delta), 0.00) AS ledger_sum,
       w.balance - COALESCE(SUM(we.amount_delta), 0.00) AS difference,
       COUNT(we.entry_id)                   AS entry_count
FROM wallets w
LEFT JOIN users u        ON u.user_id = w.user_id
LEFT JOIN publishers pb  ON pb.publisher_id = w.publisher_id
LEFT JOIN wallet_entries we ON we.wallet_id = w.wallet_id
GROUP BY w.wallet_id, w.user_id, u.username, pb.name, w.balance;
