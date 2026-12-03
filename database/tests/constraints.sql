-- Constraint checks. Run only after isolated setup succeeds.
-- Every data write below is fully qualified to gamehub_task001_test.
-- Test rows are wrapped in a transaction with ROLLBACK at the end.
-- DBeaver may auto-commit each statement; verify test_users_after_rollback = 0.
-- Any rows left by auto-commit remain only in gamehub_task001_test.
USE gamehub_task001_test;
SELECT DATABASE() AS active_schema;
SELECT COUNT(*) AS table_count
FROM information_schema.tables
WHERE table_schema = 'gamehub_task001_test' AND table_type = 'BASE TABLE';
SELECT constraint_type, COUNT(*) AS constraint_count
FROM information_schema.table_constraints
WHERE constraint_schema = 'gamehub_task001_test'
GROUP BY constraint_type
ORDER BY constraint_type;

START TRANSACTION;
INSERT INTO gamehub_task001_test.users (username, email, password_hash)
VALUES ('constraint_test_owner', 'constraint_test_owner@example.invalid', 'test-only');
SET @owner_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.users (username, email, password_hash)
VALUES ('constraint_test_buyer', 'constraint_test_buyer@example.invalid', 'test-only');
SET @buyer_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.publishers (owner_user_id, name)
VALUES (@owner_id, 'Constraint test publisher');
SET @publisher_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.games (publisher_id, title, price)
VALUES (@publisher_id, 'Constraint test game', 10.00);
SET @game_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.game_purchases
    (user_id, game_id, price_paid, commission_rate, commission_amount, publisher_payout)
VALUES (@buyer_id, @game_id, 10.00, 30.00, 3.00, 7.00);
SET @purchase_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.game_sessions (purchase_id, started_at)
VALUES (@purchase_id, NOW(6));
INSERT INTO gamehub_task001_test.item_types (game_id, name)
VALUES (@game_id, 'Constraint test item');
SET @item_type_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.inventory_items (item_type_id, owner_user_id)
VALUES (@item_type_id, @owner_id);
SET @inventory_item_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.market_listings
    (inventory_item_id, seller_id, price, commission_rate_locked)
VALUES (@inventory_item_id, @owner_id, 5.00, 30.00);
SET @listing_id = LAST_INSERT_ID();
INSERT INTO gamehub_task001_test.market_trades
    (listing_id, buyer_id, price_paid, commission_rate, commission_amount, seller_payout)
VALUES (@listing_id, @buyer_id, 5.00, 30.00, 1.50, 3.50);

-- INSERT IGNORE turns expected constraint errors into skipped rows.
-- Validate the resulting table state rather than ROW_COUNT(), which DBeaver
-- can change between SQL statements while fetching warnings.
INSERT IGNORE INTO gamehub_task001_test.games (publisher_id, title, price)
VALUES (@publisher_id, 'Constraint test negative price', -1.00);

INSERT IGNORE INTO gamehub_task001_test.game_purchases
    (user_id, game_id, price_paid, commission_rate, commission_amount, publisher_payout)
VALUES (@buyer_id, @game_id, 10.00, 30.00, 3.00, 7.00);

INSERT IGNORE INTO gamehub_task001_test.game_sessions (purchase_id, started_at)
VALUES (@purchase_id, NOW(6));

INSERT IGNORE INTO gamehub_task001_test.market_listings
    (inventory_item_id, seller_id, price, commission_rate_locked)
VALUES (@inventory_item_id, @owner_id, 5.00, 30.00);

INSERT IGNORE INTO gamehub_task001_test.market_trades
    (listing_id, buyer_id, price_paid, commission_rate, commission_amount, seller_payout)
VALUES (@listing_id, @buyer_id, 5.00, 30.00, 1.50, 3.50);

INSERT IGNORE INTO gamehub_task001_test.wallets (user_id, publisher_id, balance)
VALUES (@owner_id, @publisher_id, 0.00);

INSERT IGNORE INTO gamehub_task001_test.wallets (user_id, balance)
VALUES (@owner_id, -1.00);

SELECT 'negative_game_price' AS test_name,
    IF((SELECT COUNT(*) FROM gamehub_task001_test.games WHERE title = 'Constraint test negative price') = 0, 'PASS', 'FAIL') AS result
UNION ALL SELECT 'duplicate_purchase',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.game_purchases WHERE user_id = @buyer_id AND game_id = @game_id) = 1, 'PASS', 'FAIL')
UNION ALL SELECT 'duplicate_open_session',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.game_sessions WHERE purchase_id = @purchase_id AND ended_at IS NULL) = 1, 'PASS', 'FAIL')
UNION ALL SELECT 'duplicate_active_listing',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.market_listings WHERE inventory_item_id = @inventory_item_id AND status = 'ACTIVE') = 1, 'PASS', 'FAIL')
UNION ALL SELECT 'duplicate_trade',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.market_trades WHERE listing_id = @listing_id) = 1, 'PASS', 'FAIL')
UNION ALL SELECT 'wallet_owner_xor',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.wallets WHERE user_id = @owner_id AND publisher_id = @publisher_id) = 0, 'PASS', 'FAIL')
UNION ALL SELECT 'negative_wallet_balance',
    IF((SELECT COUNT(*) FROM gamehub_task001_test.wallets WHERE user_id = @owner_id AND balance < 0) = 0, 'PASS', 'FAIL');

ROLLBACK;
SELECT COUNT(*) AS test_users_after_rollback
FROM gamehub_task001_test.users;
