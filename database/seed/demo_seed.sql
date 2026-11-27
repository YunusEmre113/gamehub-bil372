-- TASK-005: GameHub idempotent, non-destructive demo seed.
--
-- * Yalnizca INSERT ... WHERE NOT EXISTS / UPDATE kullanir; DDL, DELETE, TRUNCATE yok.
-- * Veritabani secimi cagiran tarafa aittir (schema.sql gibi USE icermez):
--     mysql -u <kullanici> -p <hedef_db> < database/seed/demo_seed.sql
-- * Tekrar calistirmak satir sayilarini degistirmez ve mevcut bakiye/envanter/sahipligi ezmez.
-- * Duz parola yoktur; tum demo hesaplar ayni BCrypt hash'ini paylasir
--   (yerel demo parolasi README'de belirtilir). SYSTEM hesabinin hash'i hicbir
--   parolayla eslesmez ve login_enabled = FALSE'tur (D-20).

-- Uygulama DATETIME degerlerini UTC olarak okur; istemcinin yerel saat dilimiyle yazma.
SET time_zone = '+00:00';

SET @demo_hash = '$2a$10$cckI33esVnSRFXZJhN6vmuNXhgGunTakhqUJxKZcJsGrAp.HE2Lwq';
SET @no_login_hash = '!SYSTEM-LOGIN-DISABLED';
SET @demo_topup = 100.00;

-- 1. Kullanicilar -------------------------------------------------------------
INSERT INTO users (username, email, password_hash, login_enabled, is_admin)
SELECT v.username, v.email, v.password_hash, v.login_enabled, v.is_admin
FROM (
    SELECT 'SYSTEM' AS username, 'system@gamehub.local' AS email,
           @no_login_hash AS password_hash, FALSE AS login_enabled, FALSE AS is_admin
    UNION ALL SELECT 'admin',        'admin@gamehub.local',        @demo_hash, TRUE, TRUE
    UNION ALL SELECT 'alice',        'alice@gamehub.local',        @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'bob',          'bob@gamehub.local',          @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'carol',        'carol@gamehub.local',        @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'dave',         'dave@gamehub.local',         @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'erin',         'erin@gamehub.local',         @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'pixelforge',   'pixelforge@gamehub.local',   @demo_hash, TRUE, FALSE
    UNION ALL SELECT 'nebulagames',  'nebulagames@gamehub.local',  @demo_hash, TRUE, FALSE
) AS v
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.username = v.username);

-- 2. Her kullanici icin tam bir wallet ----------------------------------------
INSERT INTO wallets (user_id, balance)
SELECT u.user_id, 0.00
FROM users u
WHERE u.username IN ('SYSTEM', 'admin', 'alice', 'bob', 'carol', 'dave', 'erin',
                     'pixelforge', 'nebulagames')
  AND NOT EXISTS (SELECT 1 FROM wallets w WHERE w.user_id = u.user_id);

-- 3. Yayincilar ve yayinci wallet'lari ----------------------------------------
INSERT INTO publishers (owner_user_id, name, status)
SELECT u.user_id, v.name, 'ACTIVE'
FROM (
    SELECT 'pixelforge' AS owner_username, 'Pixel Forge Studios' AS name
    UNION ALL SELECT 'nebulagames', 'Nebula Games'
) AS v
JOIN users u ON u.username = v.owner_username
WHERE NOT EXISTS (SELECT 1 FROM publishers p WHERE p.name = v.name);

INSERT INTO wallets (publisher_id, balance)
SELECT p.publisher_id, 0.00
FROM publishers p
WHERE p.name IN ('Pixel Forge Studios', 'Nebula Games')
  AND NOT EXISTS (SELECT 1 FROM wallets w WHERE w.publisher_id = p.publisher_id);

-- 4. Turler -------------------------------------------------------------------
INSERT INTO genres (name)
SELECT v.name
FROM (
    SELECT 'Action' AS name UNION ALL SELECT 'RPG' UNION ALL SELECT 'Strategy'
    UNION ALL SELECT 'Puzzle' UNION ALL SELECT 'Sports'
) AS v
WHERE NOT EXISTS (SELECT 1 FROM genres g WHERE g.name = v.name);

-- 5. Oyunlar ve tur eslemeleri ------------------------------------------------
INSERT INTO games (publisher_id, title, description, price, status)
SELECT p.publisher_id, v.title, v.description, v.price, 'ACTIVE'
FROM (
    SELECT 'Pixel Forge Studios' AS publisher_name, 'Iron Vanguard' AS title,
           'Fast-paced arena shooter.' AS description, 29.99 AS price
    UNION ALL SELECT 'Pixel Forge Studios', 'Crystal Quest', 'Story-driven fantasy RPG.', 39.99
    UNION ALL SELECT 'Pixel Forge Studios', 'Block Drift', 'Relaxing physics puzzler.', 9.99
    UNION ALL SELECT 'Nebula Games', 'Star Command', 'Space fleet strategy.', 24.99
    UNION ALL SELECT 'Nebula Games', 'Goal Rush', 'Arcade football league.', 19.99
    UNION ALL SELECT 'Nebula Games', 'Free Cube', 'Free-to-play puzzle sampler.', 0.00
) AS v
JOIN publishers p ON p.name = v.publisher_name
WHERE NOT EXISTS (
    SELECT 1 FROM games g WHERE g.publisher_id = p.publisher_id AND g.title = v.title
);

INSERT INTO game_genres (game_id, genre_id)
SELECT g.game_id, ge.genre_id
FROM (
    SELECT 'Iron Vanguard' AS title, 'Action' AS genre
    UNION ALL SELECT 'Crystal Quest', 'RPG'
    UNION ALL SELECT 'Crystal Quest', 'Action'
    UNION ALL SELECT 'Block Drift', 'Puzzle'
    UNION ALL SELECT 'Star Command', 'Strategy'
    UNION ALL SELECT 'Goal Rush', 'Sports'
    UNION ALL SELECT 'Free Cube', 'Puzzle'
) AS v
JOIN games g ON g.title = v.title
JOIN genres ge ON ge.name = v.genre
WHERE NOT EXISTS (
    SELECT 1 FROM game_genres gg WHERE gg.game_id = g.game_id AND gg.genre_id = ge.genre_id
);

-- 6. Esya tipleri -------------------------------------------------------------
INSERT INTO item_types (game_id, name, rarity)
SELECT g.game_id, v.name, v.rarity
FROM (
    SELECT 'Iron Vanguard' AS title, 'Vanguard Helmet' AS name, 'COMMON' AS rarity
    UNION ALL SELECT 'Iron Vanguard', 'Plasma Rifle Skin', 'RARE'
    UNION ALL SELECT 'Crystal Quest', 'Crystal Sword', 'EPIC'
    UNION ALL SELECT 'Crystal Quest', 'Wanderer Cloak', 'COMMON'
    UNION ALL SELECT 'Star Command', 'Flagship Hull', 'LEGENDARY'
    UNION ALL SELECT 'Goal Rush', 'Golden Boots', 'RARE'
) AS v
JOIN games g ON g.title = v.title
WHERE NOT EXISTS (
    SELECT 1 FROM item_types it WHERE it.game_id = g.game_id AND it.name = v.name
);

-- 7. Tekil envanter kopyalari (D-14: loot yok, envanter seed ile gelir) ---------
-- Yalniz henuz hic kopyasi olmayan esya tipleri icin eklenir; sonraki pazar
-- islemleriyle degisen sahiplik tekrar calistirmada yeniden uretilmez.
INSERT INTO inventory_items (item_type_id, owner_user_id)
SELECT it.item_type_id, u.user_id
FROM (
    SELECT 'Vanguard Helmet' AS item_name, 'alice' AS owner_username
    UNION ALL SELECT 'Vanguard Helmet', 'alice'
    UNION ALL SELECT 'Vanguard Helmet', 'bob'
    UNION ALL SELECT 'Plasma Rifle Skin', 'bob'
    UNION ALL SELECT 'Plasma Rifle Skin', 'carol'
    UNION ALL SELECT 'Crystal Sword', 'carol'
    UNION ALL SELECT 'Crystal Sword', 'dave'
    UNION ALL SELECT 'Wanderer Cloak', 'alice'
    UNION ALL SELECT 'Wanderer Cloak', 'erin'
    UNION ALL SELECT 'Flagship Hull', 'dave'
    UNION ALL SELECT 'Golden Boots', 'erin'
    UNION ALL SELECT 'Golden Boots', 'bob'
) AS v
JOIN item_types it ON it.name = v.item_name
JOIN users u ON u.username = v.owner_username
WHERE NOT EXISTS (
    SELECT 1 FROM inventory_items ii WHERE ii.item_type_id = it.item_type_id
);

-- 8. Baslangic bakiyesi: ledger'li DEMO_TOPUP -----------------------------------
-- Bakiye her zaman wallet_entries toplamina esit olmalidir; bu nedenle oyuncu
-- wallet'lari bakiyeyi dogrudan degil, admin adina yazilan DEMO_TOPUP kaydiyla alir.
-- Yalniz hic hareketi olmayan wallet'lara eklenir (tekrar calistirmada ikinci
-- topup olusmaz).
INSERT INTO wallet_entries (wallet_id, entry_type, amount_delta, actor_user_id)
SELECT w.wallet_id, 'DEMO_TOPUP', @demo_topup, a.user_id
FROM wallets w
JOIN users u ON u.user_id = w.user_id
JOIN users a ON a.username = 'admin'
WHERE u.username IN ('alice', 'bob', 'carol', 'dave', 'erin')
  AND NOT EXISTS (SELECT 1 FROM wallet_entries e WHERE e.wallet_id = w.wallet_id);

UPDATE wallets w
JOIN users u ON u.user_id = w.user_id
SET w.balance = (SELECT COALESCE(SUM(e.amount_delta), 0.00)
                 FROM wallet_entries e WHERE e.wallet_id = w.wallet_id)
WHERE u.username IN ('alice', 'bob', 'carol', 'dave', 'erin');
