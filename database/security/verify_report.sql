-- TASK-014: run as gamehub_report_demo. Positives: the three views. Negatives: base tables / writes must fail (ERROR 1142).
-- mysql --force --defaults-extra-file=<report.cnf> gamehub_synth < database/security/verify_report.sql
SELECT 'POS report: v_game_sales_summary' AS check_name, COUNT(*) AS n FROM v_game_sales_summary;
SELECT 'POS report: v_market_trade_history' AS check_name, COUNT(*) AS n FROM v_market_trade_history;
SELECT 'POS report: v_wallet_reconciliation mismatches' AS check_name, SUM(difference <> 0) AS n FROM v_wallet_reconciliation;
SELECT 'NEG report: SELECT users must fail' AS check_name;
SELECT * FROM users LIMIT 1;
SELECT 'NEG report: SELECT wallets must fail' AS check_name;
SELECT * FROM wallets LIMIT 1;
SELECT 'NEG report: UPDATE via view must fail' AS check_name;
UPDATE v_wallet_reconciliation SET balance = 0;
SELECT 'NEG report: INSERT games must fail' AS check_name;
INSERT INTO games (publisher_id, title) VALUES (1, 'x');
