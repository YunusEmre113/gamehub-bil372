-- TASK-014: least-privilege roles for GameHub. Run as a MySQL ADMIN (root) in YOUR OWN session, ISOLATED schema only:
--   mysql -u root -p < database/security/roles_and_grants.sql
-- Before running: replace both CHANGE_ME passwords (never commit real passwords).
-- Schema name below is the isolated synthetic DB; the views must already exist (database/views/views.sql).
-- Roles (MySQL 8):  gamehub_app_role    -> what the Spring Boot app needs (DML only, no DDL, ledger append-only)
--                   gamehub_report_role -> read-only reporting, ONLY through the views (no base-table access)

CREATE ROLE IF NOT EXISTS 'gamehub_app_role', 'gamehub_report_role';

-- ---------- application role ----------
-- Start from a deliberately broad DML grant on the ledger tables, then REVOKE what must never happen.
GRANT SELECT, INSERT, UPDATE, DELETE ON gamehub_synth.wallet_entries TO 'gamehub_app_role';
REVOKE UPDATE, DELETE ON gamehub_synth.wallet_entries FROM 'gamehub_app_role';   -- ledger is append-only

GRANT SELECT, INSERT, UPDATE ON gamehub_synth.users              TO 'gamehub_app_role';
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.publishers         TO 'gamehub_app_role';
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.games              TO 'gamehub_app_role';
GRANT SELECT, INSERT         ON gamehub_synth.genres             TO 'gamehub_app_role';
GRANT SELECT, INSERT, DELETE ON gamehub_synth.game_genres        TO 'gamehub_app_role';
GRANT SELECT, INSERT         ON gamehub_synth.game_purchases     TO 'gamehub_app_role';  -- purchases are immutable
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.game_sessions      TO 'gamehub_app_role';  -- end session = UPDATE
GRANT SELECT, INSERT         ON gamehub_synth.item_types         TO 'gamehub_app_role';
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.inventory_items    TO 'gamehub_app_role';  -- ownership transfer
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.market_listings    TO 'gamehub_app_role';  -- sold / cancelled
GRANT SELECT, INSERT         ON gamehub_synth.market_trades      TO 'gamehub_app_role';  -- trades are immutable
GRANT SELECT, INSERT, UPDATE ON gamehub_synth.wallets            TO 'gamehub_app_role';  -- balance posting
GRANT SELECT, UPDATE         ON gamehub_synth.platform_settings  TO 'gamehub_app_role';
-- Not granted to the app: DROP/ALTER/CREATE, GRANT OPTION, DELETE on financial tables.

-- ---------- reporting role ----------
GRANT SELECT ON gamehub_synth.users TO 'gamehub_report_role';                    -- temporary, shown being revoked:
REVOKE SELECT ON gamehub_synth.users FROM 'gamehub_report_role';                 -- users holds password_hash/email
GRANT SELECT ON gamehub_synth.v_game_sales_summary    TO 'gamehub_report_role';
GRANT SELECT ON gamehub_synth.v_market_trade_history  TO 'gamehub_report_role';
GRANT SELECT ON gamehub_synth.v_wallet_reconciliation TO 'gamehub_report_role';

-- ---------- demo accounts (isolated; replace passwords) ----------
CREATE USER IF NOT EXISTS 'gamehub_app_demo'@'localhost'    IDENTIFIED BY 'CHANGE_ME';
CREATE USER IF NOT EXISTS 'gamehub_report_demo'@'localhost' IDENTIFIED BY 'CHANGE_ME';
GRANT 'gamehub_app_role'    TO 'gamehub_app_demo'@'localhost';
GRANT 'gamehub_report_role' TO 'gamehub_report_demo'@'localhost';
SET DEFAULT ROLE 'gamehub_app_role'    TO 'gamehub_app_demo'@'localhost';
SET DEFAULT ROLE 'gamehub_report_role' TO 'gamehub_report_demo'@'localhost';

SHOW GRANTS FOR 'gamehub_app_role';
SHOW GRANTS FOR 'gamehub_report_role';
