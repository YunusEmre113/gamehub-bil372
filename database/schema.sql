
CREATE DATABASE IF NOT EXISTS gamehub
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE gamehub;

CREATE TABLE users (
    user_id        BIGINT NOT NULL AUTO_INCREMENT,
    username       VARCHAR(60) NOT NULL,
    email          VARCHAR(254) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    login_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    is_admin       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE publishers (
    publisher_id   BIGINT NOT NULL AUTO_INCREMENT,
    owner_user_id  BIGINT NOT NULL,
    name           VARCHAR(180) NOT NULL,
    status         VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (publisher_id),
    CONSTRAINT ck_publishers_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT fk_publishers_owner FOREIGN KEY (owner_user_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE games (
    game_id       BIGINT NOT NULL AUTO_INCREMENT,
    publisher_id  BIGINT NOT NULL,
    title         VARCHAR(220) NOT NULL,
    description   TEXT NULL,
    price         DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    cover_url     VARCHAR(1024) NULL,
    status        VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (game_id),
    CONSTRAINT ck_games_price CHECK (price >= 0),
    CONSTRAINT ck_games_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT fk_games_publisher FOREIGN KEY (publisher_id)
        REFERENCES publishers(publisher_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_games_publisher (publisher_id),
    INDEX idx_games_status (status)
) ENGINE=InnoDB;

CREATE TABLE genres (
    genre_id  BIGINT NOT NULL AUTO_INCREMENT,
    name      VARCHAR(100) NOT NULL,
    PRIMARY KEY (genre_id),
    CONSTRAINT uq_genres_name UNIQUE (name)
) ENGINE=InnoDB;

CREATE TABLE game_genres (
    game_id   BIGINT NOT NULL,
    genre_id  BIGINT NOT NULL,
    PRIMARY KEY (game_id, genre_id),
    CONSTRAINT fk_game_genres_game FOREIGN KEY (game_id)
        REFERENCES games(game_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_game_genres_genre FOREIGN KEY (genre_id)
        REFERENCES genres(genre_id) ON DELETE CASCADE ON UPDATE RESTRICT,
    INDEX idx_game_genres_genre (genre_id)
) ENGINE=InnoDB;

CREATE TABLE game_purchases (
    purchase_id        BIGINT NOT NULL AUTO_INCREMENT,
    user_id            BIGINT NOT NULL,
    game_id            BIGINT NOT NULL,
    price_paid         DECIMAL(12,2) NOT NULL,
    commission_rate    DECIMAL(5,2) NOT NULL,
    commission_amount  DECIMAL(12,2) NOT NULL,
    publisher_payout   DECIMAL(12,2) NOT NULL,
    purchased_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (purchase_id),
    CONSTRAINT uq_game_purchases_user_game UNIQUE (user_id, game_id),
    CONSTRAINT ck_game_purchases_money CHECK (
        price_paid >= 0
        AND commission_rate BETWEEN 0 AND 100
        AND commission_amount >= 0
        AND publisher_payout >= 0
        AND commission_amount + publisher_payout = price_paid
    ),
    CONSTRAINT fk_game_purchases_user FOREIGN KEY (user_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_game_purchases_game FOREIGN KEY (game_id)
        REFERENCES games(game_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_game_purchases_game_date (game_id, purchased_at)
) ENGINE=InnoDB;

CREATE TABLE game_sessions (
    session_id        BIGINT NOT NULL AUTO_INCREMENT,
    purchase_id       BIGINT NOT NULL,
    started_at        DATETIME(6) NOT NULL,
    ended_at          DATETIME(6) NULL,
    open_purchase_id  BIGINT GENERATED ALWAYS AS (
        CASE WHEN ended_at IS NULL THEN purchase_id ELSE NULL END
    ) VIRTUAL,
    PRIMARY KEY (session_id),
    CONSTRAINT uq_game_sessions_open_purchase UNIQUE (open_purchase_id),
    CONSTRAINT ck_game_sessions_dates CHECK (
        ended_at IS NULL OR ended_at >= started_at
    ),
    CONSTRAINT fk_game_sessions_purchase FOREIGN KEY (purchase_id)
        REFERENCES game_purchases(purchase_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_game_sessions_purchase_start (purchase_id, started_at),
    INDEX idx_game_sessions_start (started_at)
) ENGINE=InnoDB;

CREATE TABLE item_types (
    item_type_id  BIGINT NOT NULL AUTO_INCREMENT,
    game_id       BIGINT NOT NULL,
    name          VARCHAR(180) NOT NULL,
    rarity        VARCHAR(40) NULL,
    PRIMARY KEY (item_type_id),
    CONSTRAINT uq_item_types_game_name UNIQUE (game_id, name),
    CONSTRAINT fk_item_types_game FOREIGN KEY (game_id)
        REFERENCES games(game_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE inventory_items (
    inventory_item_id  BIGINT NOT NULL AUTO_INCREMENT,
    item_type_id       BIGINT NOT NULL,
    owner_user_id      BIGINT NOT NULL,
    acquired_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (inventory_item_id),
    CONSTRAINT fk_inventory_items_type FOREIGN KEY (item_type_id)
        REFERENCES item_types(item_type_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_inventory_items_owner FOREIGN KEY (owner_user_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_inventory_items_owner (owner_user_id)
) ENGINE=InnoDB;

CREATE TABLE market_listings (
    listing_id              BIGINT NOT NULL AUTO_INCREMENT,
    inventory_item_id       BIGINT NOT NULL,
    seller_id               BIGINT NOT NULL,
    price                   DECIMAL(12,2) NOT NULL,
    status                  VARCHAR(12) NOT NULL DEFAULT 'ACTIVE',
    commission_rate_locked  DECIMAL(5,2) NOT NULL,
    created_at              DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    closed_at               DATETIME(6) NULL,
    active_item_id          BIGINT GENERATED ALWAYS AS (
        CASE WHEN status = 'ACTIVE' THEN inventory_item_id ELSE NULL END
    ) VIRTUAL,
    PRIMARY KEY (listing_id),
    CONSTRAINT uq_market_listings_one_active UNIQUE (active_item_id),
    CONSTRAINT ck_market_listings_price CHECK (price > 0),
    CONSTRAINT ck_market_listings_rate CHECK (commission_rate_locked BETWEEN 0 AND 100),
    CONSTRAINT ck_market_listings_status CHECK (status IN ('ACTIVE', 'SOLD', 'CANCELLED')),
    CONSTRAINT fk_market_listings_item FOREIGN KEY (inventory_item_id)
        REFERENCES inventory_items(inventory_item_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_market_listings_seller FOREIGN KEY (seller_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_market_listings_item (inventory_item_id),
    INDEX idx_market_listings_seller (seller_id),
    INDEX idx_market_listings_status_date (status, created_at)
) ENGINE=InnoDB;

CREATE TABLE market_trades (
    trade_id           BIGINT NOT NULL AUTO_INCREMENT,
    listing_id         BIGINT NOT NULL,
    buyer_id           BIGINT NOT NULL,
    price_paid         DECIMAL(12,2) NOT NULL,
    commission_rate    DECIMAL(5,2) NOT NULL,
    commission_amount  DECIMAL(12,2) NOT NULL,
    seller_payout      DECIMAL(12,2) NOT NULL,
    traded_at          DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (trade_id),
    CONSTRAINT uq_market_trades_listing UNIQUE (listing_id),
    CONSTRAINT ck_market_trades_money CHECK (
        price_paid > 0
        AND commission_rate BETWEEN 0 AND 100
        AND commission_amount >= 0
        AND seller_payout >= 0
        AND commission_amount + seller_payout = price_paid
    ),
    CONSTRAINT fk_market_trades_listing FOREIGN KEY (listing_id)
        REFERENCES market_listings(listing_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_market_trades_buyer FOREIGN KEY (buyer_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_market_trades_buyer_date (buyer_id, traded_at)
) ENGINE=InnoDB;

CREATE TABLE wallets (
    wallet_id     BIGINT NOT NULL AUTO_INCREMENT,
    user_id       BIGINT NULL,
    publisher_id  BIGINT NULL,
    balance       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (wallet_id),
    CONSTRAINT uq_wallets_user UNIQUE (user_id),
    CONSTRAINT uq_wallets_publisher UNIQUE (publisher_id),
    CONSTRAINT ck_wallets_owner_xor CHECK (
        (user_id IS NOT NULL AND publisher_id IS NULL)
        OR (user_id IS NULL AND publisher_id IS NOT NULL)
    ),
    CONSTRAINT ck_wallets_balance CHECK (balance >= 0),
    CONSTRAINT fk_wallets_user FOREIGN KEY (user_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_wallets_publisher FOREIGN KEY (publisher_id)
        REFERENCES publishers(publisher_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE wallet_entries (
    entry_id           BIGINT NOT NULL AUTO_INCREMENT,
    wallet_id          BIGINT NOT NULL,
    entry_type         VARCHAR(20) NOT NULL,
    amount_delta       DECIMAL(12,2) NOT NULL,
    market_trade_id    BIGINT NULL,
    game_purchase_id   BIGINT NULL,
    actor_user_id      BIGINT NULL,
    created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (entry_id),
    CONSTRAINT uq_wallet_entries_wallet_trade UNIQUE (wallet_id, market_trade_id),
    CONSTRAINT uq_wallet_entries_wallet_purchase UNIQUE (wallet_id, game_purchase_id),
    CONSTRAINT ck_wallet_entries_source CHECK (
        (entry_type = 'MARKET_TRADE'
            AND market_trade_id IS NOT NULL AND game_purchase_id IS NULL)
        OR (entry_type = 'GAME_PURCHASE'
            AND game_purchase_id IS NOT NULL AND market_trade_id IS NULL)
        OR (entry_type = 'DEMO_TOPUP'
            AND market_trade_id IS NULL AND game_purchase_id IS NULL
            AND actor_user_id IS NOT NULL AND amount_delta > 0)
    ),
    CONSTRAINT fk_wallet_entries_wallet FOREIGN KEY (wallet_id)
        REFERENCES wallets(wallet_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_wallet_entries_trade FOREIGN KEY (market_trade_id)
        REFERENCES market_trades(trade_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_wallet_entries_purchase FOREIGN KEY (game_purchase_id)
        REFERENCES game_purchases(purchase_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_wallet_entries_actor FOREIGN KEY (actor_user_id)
        REFERENCES users(user_id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    INDEX idx_wallet_entries_wallet_date (wallet_id, created_at),
    INDEX idx_wallet_entries_trade (market_trade_id),
    INDEX idx_wallet_entries_purchase (game_purchase_id),
    INDEX idx_wallet_entries_actor (actor_user_id)
) ENGINE=InnoDB;

CREATE TABLE platform_settings (
    setting_key    VARCHAR(100) NOT NULL,
    setting_value  VARCHAR(255) NOT NULL,
    updated_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
                   ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (setting_key)
) ENGINE=InnoDB;

INSERT INTO platform_settings (setting_key, setting_value)
VALUES ('GAME_COMMISSION_RATE', '30.00'),
       ('MARKET_COMMISSION_RATE', '30.00');

SELECT VERSION() AS mysql_version;
SELECT COUNT(*) AS gamehub_table_count
FROM information_schema.tables
WHERE table_schema = 'gamehub' AND table_type = 'BASE TABLE';
