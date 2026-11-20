-- TASK-004 DBeaver DB-side smoke check.
-- Run the WHOLE script once with Execute SQL Script (Alt+X).
-- Every table reference is fully qualified to gamehub_test_isolated.
-- The active DBeaver database selector may point elsewhere; no DML targets it.
-- No schema changes, committed data, account password, or application code execution.
-- If an error stops the script before ROLLBACK, execute ROLLBACK once in the SAME connection;
-- do not rerun the whole script before reporting the error.

SELECT DATABASE() AS active_dbeaver_schema,
       (SELECT COUNT(*) FROM information_schema.tables
        WHERE table_schema = 'gamehub_test_isolated' AND table_type = 'BASE TABLE')
           AS isolated_table_count;

START TRANSACTION;
SET @task004_test_username = CONCAT('task004_', REPLACE(UUID(), '-', ''));
SET @task004_test_email = CONCAT(@task004_test_username, '@example.test');

INSERT INTO gamehub_test_isolated.users (username, email, password_hash)
VALUES (@task004_test_username, @task004_test_email, 'TASK004_ROLLBACK_ONLY_NOT_A_PASSWORD');
SET @task004_test_user_id = LAST_INSERT_ID();

INSERT INTO gamehub_test_isolated.wallets (user_id)
VALUES (@task004_test_user_id);

SELECT 'before_rollback' AS phase,
       (SELECT COUNT(*) FROM gamehub_test_isolated.users
        WHERE user_id = @task004_test_user_id) AS test_users,
       (SELECT COUNT(*) FROM gamehub_test_isolated.wallets
        WHERE user_id = @task004_test_user_id) AS test_wallets;

ROLLBACK;

SELECT 'after_rollback' AS phase,
       (SELECT COUNT(*) FROM gamehub_test_isolated.users
        WHERE user_id = @task004_test_user_id) AS test_users,
       (SELECT COUNT(*) FROM gamehub_test_isolated.wallets
        WHERE user_id = @task004_test_user_id) AS test_wallets;
