-- Q02 — Tür bazında oynama süresi ve aktif oyuncu oranı (TASK-016, R-13)
-- Soru: Her türde kaç kişi oyun sahibi, bunların yüzde kaçı oyunu gerçekten oynamış ve tür başına
--       toplam/ortalama oynama süresi nedir?
-- Tablolar (5): genres, game_genres, game_purchases, game_sessions, games
-- Yapılar: CTE (WITH), çok tablolu JOIN, GROUP BY, COUNT(DISTINCT), LEFT JOIN, türetilmiş oran
-- Sayım kuralı: birden çok türe ait bir oyunun lisansı/oturumu her türünde bir kez sayılır (tür
--   bazında analiz). Aynı tür içinde çift sayım yok: (game_id, genre_id) game_genres'ta PK.
--   Açık (ended_at IS NULL) oturumlar süreye katılmaz. Yalnız ACTIVE oyunlar.

WITH owners AS (
    SELECT gg.genre_id,
           COUNT(*)                   AS licences,
           COUNT(DISTINCT gp.user_id) AS owners
    FROM game_purchases gp
    JOIN games g        ON g.game_id = gp.game_id AND g.status = 'ACTIVE'
    JOIN game_genres gg ON gg.game_id = gp.game_id
    GROUP BY gg.genre_id
),
play AS (
    SELECT gg.genre_id,
           COUNT(*)                                             AS sessions,
           COUNT(DISTINCT gp.user_id)                           AS active_players,
           SUM(TIMESTAMPDIFF(SECOND, s.started_at, s.ended_at)) AS play_seconds
    FROM game_sessions s
    JOIN game_purchases gp ON gp.purchase_id = s.purchase_id
    JOIN games g           ON g.game_id = gp.game_id AND g.status = 'ACTIVE'
    JOIN game_genres gg    ON gg.game_id = gp.game_id
    WHERE s.ended_at IS NOT NULL
    GROUP BY gg.genre_id
)
SELECT ge.genre_id,
       ge.name                                                AS genre,
       o.licences,
       o.owners,
       COALESCE(p.active_players, 0)                          AS active_players,
       ROUND(100 * COALESCE(p.active_players, 0) / o.owners, 2) AS active_owner_pct,
       COALESCE(p.sessions, 0)                                AS sessions,
       ROUND(COALESCE(p.play_seconds, 0) / 3600, 1)           AS play_hours,
       ROUND(p.play_seconds / p.sessions / 60, 1)             AS avg_session_minutes
FROM genres ge
JOIN owners o    ON o.genre_id = ge.genre_id
LEFT JOIN play p ON p.genre_id = ge.genre_id
ORDER BY play_hours DESC, ge.genre_id;
