-- Q01 — En yüksek net yayıncı gelirine sahip oyunlar (TASK-016, R-13)
-- Soru: Hangi oyunlar yayıncısına en çok net gelir (komisyon sonrası pay) kazandırıyor ve platform
--       bu oyunlardan ne kadar komisyon alıyor? Yalnız yeterli satış hacmi olan oyunlar listelenir.
-- Tablolar (3): game_purchases, games, publishers
-- Yapılar: 3 tablo JOIN, GROUP BY, HAVING, ORDER BY, LIMIT
-- Çift sayım yok: her game_purchases satırı tek bir lisans satışıdır; ledger (wallet_entries) kullanılmaz.
-- Parametre: @min_sales (HAVING eşiği). Hedef şema: gamehub_synth.

SET @min_sales := 300;

SELECT p.publisher_id,
       p.name                                   AS publisher_name,
       g.game_id,
       g.title,
       COUNT(*)                                 AS sales,
       SUM(gp.price_paid)                       AS gross_revenue,
       SUM(gp.commission_amount)                AS platform_commission,
       SUM(gp.publisher_payout)                 AS publisher_net,
       ROUND(AVG(gp.commission_rate), 2)        AS avg_commission_rate
FROM game_purchases gp
JOIN games g      ON g.game_id = gp.game_id
JOIN publishers p ON p.publisher_id = g.publisher_id
GROUP BY p.publisher_id, p.name, g.game_id, g.title
HAVING COUNT(*) >= @min_sales
ORDER BY publisher_net DESC, g.game_id
LIMIT 20;
