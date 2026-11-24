-- Q05 — Yayıncıların aylık satışları ve eğilim (TASK-016, R-13)
-- Soru: Her yayıncının aylık lisans satışı ve net geliri önceki aya göre nasıl değişiyor; kümülatif
--       gelir ve 3 aylık hareketli ortalama nedir? Yayıncının güncel cüzdan bakiyesi ile birlikte.
-- Tablolar (4): publishers, games, game_purchases, wallets
-- Yapılar: CTE, 4 tablo JOIN, GROUP BY, window LAG(), SUM() OVER (kümülatif), AVG() OVER (ROWS çerçevesi)
-- Çift sayım yok: aylık toplam game_purchases üzerinden; wallets yayıncı başına tek satır (UNIQUE
--   publisher_id) olduğu için JOIN satır çoğaltmaz. Bakiye pazar/topup içermez; yayıncı cüzdanı yalnız
--   GAME_PURCHASE kredisi alır.

WITH monthly AS (
    SELECT p.publisher_id,
           p.name                                 AS publisher_name,
           DATE_FORMAT(gp.purchased_at, '%Y-%m')  AS sales_month,
           COUNT(*)                               AS sales,
           SUM(gp.publisher_payout)               AS net_revenue
    FROM publishers p
    JOIN games g           ON g.publisher_id = p.publisher_id
    JOIN game_purchases gp ON gp.game_id = g.game_id
    GROUP BY p.publisher_id, p.name, sales_month
)
SELECT m.publisher_id,
       m.publisher_name,
       m.sales_month,
       m.sales,
       m.net_revenue,
       LAG(m.net_revenue) OVER w                                        AS prev_month_revenue,
       ROUND(100 * (m.net_revenue - LAG(m.net_revenue) OVER w)
             / NULLIF(LAG(m.net_revenue) OVER w, 0), 1)                 AS growth_pct,
       SUM(m.net_revenue) OVER (w ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW) AS cumulative_revenue,
       ROUND(AVG(m.net_revenue) OVER (w ROWS BETWEEN 2 PRECEDING AND CURRENT ROW), 2) AS moving_avg_3m,
       wl.balance                                                       AS current_wallet_balance
FROM monthly m
JOIN wallets wl ON wl.publisher_id = m.publisher_id
WINDOW w AS (PARTITION BY m.publisher_id ORDER BY m.sales_month)
ORDER BY m.publisher_id, m.sales_month;
