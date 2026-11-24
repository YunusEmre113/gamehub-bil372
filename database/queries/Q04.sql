-- Q04 — Oyuncuların toplam harcaması ve kayıt dönemine göre sırası (TASK-016, R-13)
-- Soru: Her kayıt ayı grubunda (cohort) en çok harcayan oyuncular kim, genel harcama çeyreğinde
--       nerede duruyorlar ve ortalamanın üstündeler mi?
-- Tablolar (3): users, wallets, wallet_entries
-- Yapılar: CTE, 3 tablo JOIN, GROUP BY/HAVING, window RANK() ve NTILE() (PARTITION BY), skaler alt sorgu
-- Çift sayım yok: bir oyun alımı/pazar işlemi 3 ledger satırı üretir (alıcı −, satıcı/yayıncı +, SYSTEM +).
--   Harcama yalnız ALICININ KENDİ kullanıcı cüzdanındaki tek negatif satırdan hesaplanır; satıcı ve SYSTEM
--   bacakları pozitif olduğu için dışarıda kalır. DEMO_TOPUP pozitiftir ve harcama değildir.
--   Doğrulama: SUM(total_spent) = SUM(game_purchases.price_paid) + SUM(market_trades.price_paid).

WITH spend AS (
    SELECT u.user_id,
           u.username,
           DATE_FORMAT(u.created_at, '%Y-%m')                                        AS cohort,
           -SUM(CASE WHEN we.entry_type = 'GAME_PURCHASE' THEN we.amount_delta ELSE 0 END) AS game_spent,
           -SUM(CASE WHEN we.entry_type = 'MARKET_TRADE'  THEN we.amount_delta ELSE 0 END) AS market_spent,
           -SUM(we.amount_delta)                                                     AS total_spent,
           COUNT(*)                                                                  AS purchases
    FROM users u
    JOIN wallets w         ON w.user_id = u.user_id
    JOIN wallet_entries we ON we.wallet_id = w.wallet_id
    WHERE we.amount_delta < 0
      AND we.entry_type IN ('GAME_PURCHASE', 'MARKET_TRADE')
      AND u.username <> 'SYSTEM'
    GROUP BY u.user_id, u.username, cohort
    HAVING SUM(we.amount_delta) < 0
),
ranked AS (
    SELECT s.*,
           RANK()   OVER (PARTITION BY s.cohort ORDER BY s.total_spent DESC) AS rank_in_cohort,
           NTILE(4) OVER (ORDER BY s.total_spent DESC)                       AS spend_quartile,
           s.total_spent > (SELECT AVG(x.total_spent) FROM spend x)          AS above_average
    FROM spend s
)
SELECT cohort, rank_in_cohort, user_id, username, total_spent, game_spent, market_spent,
       purchases, spend_quartile, above_average
FROM ranked
WHERE rank_in_cohort <= 3
ORDER BY cohort, rank_in_cohort, user_id;
