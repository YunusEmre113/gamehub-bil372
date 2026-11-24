-- TASK-014: run as gamehub_app_demo (cnf file). Each statement is labelled; negatives must fail with ERROR 1142/1044.
-- mysql --force --defaults-extra-file=<app.cnf> gamehub_synth < database/security/verify_app.sql
SELECT 'POS app: SELECT users' AS check_name, COUNT(*) AS n FROM users;
START TRANSACTION;
UPDATE wallets SET balance = balance WHERE wallet_id = 1;  -- POS: UPDATE wallets allowed (no-op)
SELECT 'POS app: UPDATE wallets ok' AS check_name;
ROLLBACK;
SELECT 'NEG app: UPDATE wallet_entries must fail' AS check_name;
UPDATE wallet_entries SET amount_delta = amount_delta WHERE entry_id = 1;
SELECT 'NEG app: DELETE wallet_entries must fail' AS check_name;
DELETE FROM wallet_entries WHERE entry_id = -1;
SELECT 'NEG app: DELETE game_purchases must fail' AS check_name;
DELETE FROM game_purchases WHERE purchase_id = -1;
SELECT 'NEG app: DROP TABLE must fail' AS check_name;
DROP TABLE platform_settings;
SELECT 'NEG app: CREATE TABLE must fail' AS check_name;
CREATE TABLE zz_probe (id INT);
