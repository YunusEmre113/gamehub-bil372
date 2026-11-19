# TASK-001 — Kaynak ve şema denetimi

- **Durum:** BLOCKED; statik inceleme tamamlandı, gerçek MySQL doğrulaması bekliyor.
- **Uygulayan / tarih:** Codex (YunusEmre113 oturumu), 2026-11-19
- **İlgili plan ve karar:** `docs/plans/01-foundation.md`; D-01, D-08; OPEN-01, OPEN-04
- **Branch / commit / PR:** `feature/TASK-001-schema-audit`; `06a784c`; [taslak PR #1](https://github.com/YunusEmre113/gamehub-bil372/pull/1).

## Yapılan işler

- `database/schema.sql` ve orijinal `sources/372ProjeGamehub (1).sql` SHA-256 eşitliği doğrulandı: `01E920918A4E82D4657A40758A4C60C4B42623B16F47B9DE21F0332DDD8EF598`.
- Statik envanter: 14 tablo, 14 primary key, 20 foreign key, 12 CHECK, 12 UNIQUE, 15 açık KEY/INDEX. Tablolar: `users`, `publishers`, `games`, `genres`, `game_genres`, `game_purchases`, `game_sessions`, `item_types`, `inventory_items`, `market_listings`, `market_trades`, `wallets`, `wallet_entries`, `platform_settings`.
- Tüm tablolar `ENGINE=InnoDB`. Şema başında `CREATE DATABASE IF NOT EXISTS gamehub` ve `USE gamehub` bulunduğu için doğrudan çalıştırılması güvenli değil.
- `game_sessions.open_purchase_id` UNIQUE yalnız satın alma başına tek açık oturumu güvenceye alır; kullanıcı genelindeki kural OPEN-01 olarak açık.
- Ortamda `mysql`, `mysqld`, `mariadb`, `docker` komutları tespit edilmedi. Güvenli MySQL bağlantı hedefi ve test veritabanı belirlenemedi.

## Dokunulan dosyalar

| Yol | Neden değişti? |
|---|---|
| `docs/progress/TASK-001.md` | Gerçek inceleme ve ortam kanıtı |
| `docs/tasks.md` | Görev durumunu ve ilerleme bağlantısını kaydetme |

## Kabul kriterleri

- [x] 14 tablo ve constraint envanteri raporlandı.
- [x] Kaynak SQL ile başlangıç kopyasının birebir eşitliği doğrulandı.
- [ ] İzole DB bağlantı hedefi, sürümü ve izinleri doğrulandı.
- [ ] Şema ve negatif constraint testleri izole MySQL üzerinde çalıştırıldı.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `Get-FileHash -Algorithm SHA256` iki SQL dosyası | PASSED | Aynı hash |
| PowerShell regex ile `CREATE TABLE`, `PRIMARY KEY`, `FOREIGN KEY`, `CHECK`, `UNIQUE`, `KEY/INDEX` sayımı | PASSED | 14 / 14 / 20 / 12 / 12 / 15 |
| `mysql --version` | FAILED | Komut bulunamadı |
| `SELECT VERSION()`, `SELECT DATABASE()`, `SHOW TABLES`, constraint negatif testleri | NOT_RUN | MySQL istemcisi ve izole test hedefi yok |

## Veri/şema ve güvenlik etkisi

SQL dosyaları değiştirilmedi; herhangi bir DB'ye bağlantı veya DDL çalıştırma yapılmadı.

## Bilinen sorunlar ve devam adımı

- İzole MySQL 8.x test sunucusu ve bağlantı bilgileri sağlanınca, `gamehub` sabit adının hedef üzerindeki etkisi doğrulanıp yalnız güvenli hedefte kurulum/test yapılmalı.
- OPEN-01 oturum kuralı TASK-003 kararı olmadan uygulanmamalı.
