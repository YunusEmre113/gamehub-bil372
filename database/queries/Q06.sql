-- Q06 — Pazarda ortalamanın üzerinde kazanan satıcılar
-- Soru: Hangi oyuncular pazarda ortalama bir satıcıdan daha çok kazanıyor ve bu kazanç, oyunlara
--       harcadıkları paranın yüzde kaçını karşılıyor?
-- Tablolar (4): market_trades, market_listings, users; alt sorguda game_purchases
-- Yapılar: 3 tablo JOIN, GROUP BY, HAVING içinde iç içe alt sorgu (satıcı başına ortalama kazanç),
--          SELECT içinde ilişkili (correlated) alt sorgu (satıcının oyun harcaması)
-- Çift sayım yok: market_trades.listing_id UNIQUE olduğu için her satış tek satıcıya bağlanır; oyun
--       harcaması JOIN yerine alt sorguda toplandığı için satış satırlarıyla çoğalmaz.
-- Hedef şema: gamehub_synth.

SELECT u.user_id,
       u.username,
       COUNT(*)                                                 AS items_sold,
       SUM(t.seller_payout)                                     AS market_income,
       (SELECT COALESCE(SUM(gp.price_paid), 0)
        FROM game_purchases gp
        WHERE gp.user_id = u.user_id)                           AS game_spending,
       ROUND(100 * SUM(t.seller_payout)
             / NULLIF((SELECT SUM(gp2.price_paid)
                       FROM game_purchases gp2
                       WHERE gp2.user_id = u.user_id), 0), 1)   AS income_to_spending_pct
FROM market_trades t
JOIN market_listings l ON l.listing_id = t.listing_id
JOIN users u           ON u.user_id = l.seller_id
GROUP BY u.user_id, u.username
HAVING SUM(t.seller_payout) > (SELECT AVG(s.income)
                               FROM (SELECT SUM(t2.seller_payout) AS income
                                     FROM market_trades t2
                                     JOIN market_listings l2 ON l2.listing_id = t2.listing_id
                                     GROUP BY l2.seller_id) s)
ORDER BY market_income DESC, u.user_id
LIMIT 20;
