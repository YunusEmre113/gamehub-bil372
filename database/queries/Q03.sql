-- Q03 — Pazar eşya türlerine göre işlem hacmi, fiyat ve komisyon (TASK-016, R-13)
-- Soru: Hangi eşya türleri pazarda en çok el değiştiriyor; ortalama fiyatları pazar ortalamasının
--       ne kadar üstünde/altında, platform ne kadar komisyon alıyor ve ilanlar kaç günde satılıyor?
-- Tablolar (5): market_trades, market_listings, inventory_items, item_types, games
-- Yapılar: 5 tablo JOIN, GROUP BY, HAVING, skaler alt sorgu (pazar ortalaması), ORDER BY
-- Çift sayım yok: market_trades.listing_id UNIQUE; her işlem tek ilan → tek eşya → tek tür.
-- Parametre: @min_trades (HAVING eşiği). Hedef şema: gamehub_synth.

SET @min_trades := 50;

SELECT it.item_type_id,
       it.name                                                  AS item_type,
       it.rarity,
       g.title                                                  AS game,
       COUNT(*)                                                 AS trades,
       SUM(t.price_paid)                                        AS volume,
       ROUND(AVG(t.price_paid), 2)                              AS avg_price,
       ROUND(AVG(t.price_paid)
             / (SELECT AVG(t2.price_paid) FROM market_trades t2), 2) AS price_vs_market_avg,
       SUM(t.commission_amount)                                 AS platform_commission,
       ROUND(100 * SUM(t.commission_amount) / SUM(t.price_paid), 2) AS effective_commission_pct,
       ROUND(AVG(TIMESTAMPDIFF(SECOND, l.created_at, t.traded_at)) / 86400, 1) AS avg_days_to_sell
FROM market_trades t
JOIN market_listings l  ON l.listing_id = t.listing_id
JOIN inventory_items ii ON ii.inventory_item_id = l.inventory_item_id
JOIN item_types it      ON it.item_type_id = ii.item_type_id
JOIN games g            ON g.game_id = it.game_id
GROUP BY it.item_type_id, it.name, it.rarity, g.title
HAVING COUNT(*) >= @min_trades
ORDER BY volume DESC, it.item_type_id
LIMIT 20;
