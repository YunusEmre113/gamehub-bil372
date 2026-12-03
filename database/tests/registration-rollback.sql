-- Registration check: user and wallet are written and rolled back together.
-- Run the WHOLE script once with Execute SQL Script (Alt+X).
-- Every table reference is fully qualified to gamehub_task001_test.
-- The active DBeaver database selector may point elsewhere; no DML targets it.
-- No schema changes, committed data, account password, or application code execution.
-- If an error stops the script before ROLLBACK, execute ROLLBACK once in the SAME connection;
-- do not rerun the whole script before reporting the error.

SELECT DATABASE() AS active_dbeaver_schema,
       (SELECT COUNT(*) FROM information_schema.tables
        WHERE table_schema = 'gamehub_task001_test' AND table_type = 'BASE TABLE')
           AS isolated_table_count;

START TRANSACTION;
SET @test_username = CONCAT('regtest_', REPLACE(UUID(), '-', ''));
SET @test_email = CONCAT(@test_username, '@example.test');

INSERT INTO gamehub_task001_test.users (username, email, password_hash)
VALUES (@test_username, @test_email, 'ROLLBACK_ONLY_NOT_A_PASSWORD');
SET @test_user_id = LAST_INSERT_ID();

INSERT INTO gamehub_task001_test.wallets (user_id)
VALUES (@test_user_id);

SELECT 'before_rollback' AS phase,
       (SELECT COUNT(*) FROM gamehub_task001_test.users
        WHERE user_id = @test_user_id) AS test_users,
       (SELECT COUNT(*) FROM gamehub_task001_test.wallets
        WHERE user_id = @test_user_id) AS test_wallets;

ROLLBACK;

SELECT 'after_rollback' AS phase,
       (SELECT COUNT(*) FROM gamehub_task001_test.users
        WHERE user_id = @test_user_id) AS test_users,
       (SELECT COUNT(*) FROM gamehub_task001_test.wallets
        WHERE user_id = @test_user_id) AS test_wallets;
