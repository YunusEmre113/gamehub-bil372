-- Çapraz doğrulama: Q01–Q06 toplamlarını, aynı iş gerçeğini başka bir yoldan (çoğunlukla ledger
-- üzerinden) hesaplayan bağımsız SQL ile karşılaştırır. Her satır `check_name, expected, actual, result`
-- döner; result = 'OK' beklenir. Salt okunur. Hedef şema: gamehub_synth.

-- V1 (Q01): tüm oyunlar için yayıncı net geliri = yayıncı cüzdanlarına yazılan GAME_PURCHASE kredileri
SELECT 'V1 Q01 publisher_net = publisher ledger credits' AS check_name,
       (SELECT SUM(gp.publisher_payout) FROM game_purchases gp
          JOIN games g ON g.game_id = gp.game_id JOIN publishers p ON p.publisher_id = g.publisher_id) AS expected,
       (SELECT SUM(we.amount_delta) FROM wallet_entries we JOIN wallets w ON w.wallet_id = we.wallet_id
         WHERE w.publisher_id IS NOT NULL AND we.entry_type = 'GAME_PURCHASE') AS actual
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V2 (Q01): komisyon toplamı = SYSTEM cüzdanının GAME_PURCHASE kredileri
SELECT 'V2 Q01 platform_commission = SYSTEM game credits',
       (SELECT SUM(commission_amount) FROM game_purchases),
       (SELECT SUM(we.amount_delta) FROM wallet_entries we JOIN wallets w ON w.wallet_id = we.wallet_id
          JOIN users u ON u.user_id = w.user_id WHERE u.username = 'SYSTEM' AND we.entry_type = 'GAME_PURCHASE')
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V3 (Q02): tür başına lisans sayısı = game_genres üzerinden bağımsız sayım (ACTIVE oyunlar, tüm türler toplamı)
SELECT 'V3 Q02 sum(licences) = purchases x genres of active games',
       (SELECT COUNT(*) FROM game_purchases gp JOIN game_genres gg ON gg.game_id = gp.game_id
          WHERE gp.game_id IN (SELECT game_id FROM games WHERE status = 'ACTIVE')),
       (SELECT SUM(x.licences) FROM (
            SELECT gg.genre_id, COUNT(*) AS licences FROM game_purchases gp
            JOIN games g ON g.game_id = gp.game_id AND g.status = 'ACTIVE'
            JOIN game_genres gg ON gg.game_id = gp.game_id GROUP BY gg.genre_id) x)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V4 (Q02): aktif oyuncu sayısı hiçbir türde sahip sayısını aşmaz
SELECT 'V4 Q02 genres where active_players > owners', 0,
       (SELECT COUNT(*) FROM (
            SELECT gg.genre_id,
                   COUNT(DISTINCT gp.user_id) AS owners,
                   COUNT(DISTINCT CASE WHEN EXISTS (SELECT 1 FROM game_sessions s
                                                     WHERE s.purchase_id = gp.purchase_id AND s.ended_at IS NOT NULL)
                                       THEN gp.user_id END) AS active_players
            FROM game_purchases gp JOIN game_genres gg ON gg.game_id = gp.game_id
            GROUP BY gg.genre_id) x WHERE x.active_players > x.owners)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V5 (Q03): eşik olmadan tür bazında işlem sayıları toplamı = tüm işlemler; hacim = SYSTEM+satıcı kredileri
SELECT 'V5 Q03 sum(trades by item type) = count(market_trades)',
       (SELECT COUNT(*) FROM market_trades),
       (SELECT SUM(x.trades) FROM (
            SELECT it.item_type_id, COUNT(*) AS trades FROM market_trades t
            JOIN market_listings l ON l.listing_id = t.listing_id
            JOIN inventory_items ii ON ii.inventory_item_id = l.inventory_item_id
            JOIN item_types it ON it.item_type_id = ii.item_type_id GROUP BY it.item_type_id) x)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

SELECT 'V6 Q03 market volume = positive MARKET_TRADE ledger legs',
       (SELECT SUM(price_paid) FROM market_trades),
       (SELECT SUM(amount_delta) FROM wallet_entries WHERE entry_type = 'MARKET_TRADE' AND amount_delta > 0)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V7 (Q04): ledger'dan hesaplanan toplam harcama = alım ve işlem tablolarındaki ödenen tutarlar
SELECT 'V7 Q04 total_spent (ledger) = game + market price_paid',
       (SELECT SUM(price_paid) FROM game_purchases) + (SELECT SUM(price_paid) FROM market_trades),
       (SELECT -SUM(we.amount_delta) FROM users u JOIN wallets w ON w.user_id = u.user_id
          JOIN wallet_entries we ON we.wallet_id = w.wallet_id
         WHERE we.amount_delta < 0 AND we.entry_type IN ('GAME_PURCHASE', 'MARKET_TRADE') AND u.username <> 'SYSTEM')
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V8 (Q04): her alım/işlem alıcı cüzdanında tam olarak bir negatif satır üretir (çift sayım koruması)
SELECT 'V8 Q04 negative legs = purchases + trades',
       (SELECT COUNT(*) FROM game_purchases) + (SELECT COUNT(*) FROM market_trades),
       (SELECT COUNT(*) FROM wallet_entries WHERE amount_delta < 0 AND entry_type IN ('GAME_PURCHASE', 'MARKET_TRADE'))
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V9 (Q05): aylık gelirlerin toplamı = toplam yayıncı payı; her yayıncının son kümülatif değeri = kendi toplamı
SELECT 'V9 Q05 sum(monthly net_revenue) = sum(publisher_payout)',
       (SELECT SUM(publisher_payout) FROM game_purchases),
       (SELECT SUM(x.net_revenue) FROM (
            SELECT g.publisher_id, DATE_FORMAT(gp.purchased_at, '%Y-%m') AS m, SUM(gp.publisher_payout) AS net_revenue
            FROM games g JOIN game_purchases gp ON gp.game_id = g.game_id GROUP BY g.publisher_id, m) x)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V10 (Q05): yayıncı cüzdan bakiyesi = o yayıncının toplam payı (yayıncı cüzdanı yalnız GAME_PURCHASE alır)
SELECT 'V10 Q05 publishers whose balance <> total payout', 0,
       (SELECT COUNT(*) FROM wallets w
          LEFT JOIN (SELECT g.publisher_id, SUM(gp.publisher_payout) AS payout
                     FROM games g JOIN game_purchases gp ON gp.game_id = g.game_id GROUP BY g.publisher_id) s
            ON s.publisher_id = w.publisher_id
         WHERE w.publisher_id IS NOT NULL AND w.balance <> COALESCE(s.payout, 0))
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;

-- V11 (Q06): tüm satıcıların pazar kazancı = SYSTEM dışındaki kullanıcı cüzdanlarına yazılan pozitif MARKET_TRADE kredileri
SELECT 'V11 Q06 seller income = user MARKET_TRADE credits',
       (SELECT SUM(we.amount_delta) FROM wallet_entries we JOIN wallets w ON w.wallet_id = we.wallet_id
          JOIN users u ON u.user_id = w.user_id
         WHERE we.entry_type = 'MARKET_TRADE' AND we.amount_delta > 0 AND u.username <> 'SYSTEM'),
       (SELECT SUM(x.income) FROM (
            SELECT SUM(t.seller_payout) AS income FROM market_trades t
            JOIN market_listings l ON l.listing_id = t.listing_id
            JOIN users u ON u.user_id = l.seller_id GROUP BY u.user_id) x)
INTO @c, @e, @a;
SELECT @c AS check_name, @e AS expected, @a AS actual, IF(@e = @a, 'OK', 'FAIL') AS result;
