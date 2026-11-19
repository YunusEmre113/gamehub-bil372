# TASK-001 — Kaynak ve şema denetimi

- **Durum:** DONE; izole şema ve negatif kısıt testleri doğrulandı.
- **Uygulayan / tarih:** Codex (YunusEmre113 oturumu), 2026-11-19
- **İlgili plan ve karar:** `docs/plans/01-foundation.md`; D-01, D-08; OPEN-01, OPEN-04
- **Branch / commit / PR:** `feature/TASK-001-schema-audit`; `28bbcd5` ve sonraki merge commit; [taslak PR #1](https://github.com/YunusEmre113/gamehub-bil372/pull/1).

## Yapılan işler

- `database/schema.sql` ve orijinal `sources/372ProjeGamehub (1).sql` SHA-256 eşitliği doğrulandı: `01E920918A4E82D4657A40758A4C60C4B42623B16F47B9DE21F0332DDD8EF598`.
- Statik envanter: 14 tablo, 14 primary key, 20 foreign key, 12 CHECK, 12 UNIQUE, 15 açık KEY/INDEX. Tablolar: `users`, `publishers`, `games`, `genres`, `game_genres`, `game_purchases`, `game_sessions`, `item_types`, `inventory_items`, `market_listings`, `market_trades`, `wallets`, `wallet_entries`, `platform_settings`.
- Tüm tablolar `ENGINE=InnoDB`. Şema başında `CREATE DATABASE IF NOT EXISTS gamehub` ve `USE gamehub` bulunduğu için doğrudan çalıştırılması güvenli değil.
- `game_sessions.open_purchase_id` UNIQUE yalnız satın alma başına tek açık oturumu güvenceye alır; kullanıcı genelindeki kural OPEN-01 olarak açık.
- MySQL 8.0.46 kurulu (`C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe`) ve `MySQL80` servisi çalışıyor. DBeaver bağlantısı `localhost:3306`, sorgu sonucu `root@localhost`.
- Mevcut `gamehub` korunarak `gamehub_task001_test` adlı ayrı veritabanı kuruldu; kullanıcı DBeaver çıktısında 14 tabloyu doğruladığını bildirdi. Kurulum için kaynak SQL'in yalnız veritabanı adını test adına yönlendiren ve tüm tablo adlarını açıkça niteleyen geçici kopyası `.tools/TASK-001-isolated-setup.sql` kullanıldı; kaynak dosyalar değiştirilmedi.
- DBeaver ekranında test şeması constraint envanteri doğrulandı: CHECK 12, FOREIGN KEY 20, PRIMARY KEY 14, UNIQUE 12. İlk negatif denemede MySQL 7 beklenen kısıt uyarısını verdi ve işlem sonunda test kullanıcı sayısı 0 oldu. İlk özet sorgusu `ROW_COUNT()` ile DBeaver arasında uyumsuz sonuç verdiği için yanlış `FAIL` etiketleri üretti; kontrol tablo sayımlarıyla düzeltildi. Kullanıcının ikinci çalışma raporunda 7 PASS ve rollback sonrası 0 test kullanıcısı var.

## Dokunulan dosyalar

| Yol | Neden değişti? |
|---|---|
| `docs/progress/TASK-001.md` | Gerçek inceleme ve ortam kanıtı |
| `docs/tasks.md` | Görev durumunu ve ilerleme bağlantısını kaydetme |
| `database/tests/TASK-001-constraints.sql` | İzole şemada kısıtları tekrar çalıştırılabilir biçimde sınama |

## Kabul kriterleri

- [x] 14 tablo ve constraint envanteri raporlandı.
- [x] Kaynak SQL ile başlangıç kopyasının birebir eşitliği doğrulandı.
- [x] İzole DB bağlantı hedefi ve sürümü doğrulandı; şema kuruldu.
- [x] Negatif constraint testlerinin düzeltilmiş sonuç özeti doğrulandı.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `Get-FileHash -Algorithm SHA256` iki SQL dosyası | PASSED | Aynı hash |
| PowerShell regex ile `CREATE TABLE`, `PRIMARY KEY`, `FOREIGN KEY`, `CHECK`, `UNIQUE`, `KEY/INDEX` sayımı | PASSED | 14 / 14 / 20 / 12 / 12 / 15 |
| Tam yoldan `mysql.exe --version` ve DBeaver `SELECT VERSION(), CURRENT_USER()` | PASSED | 8.0.46, `root@localhost` |
| DBeaver ile izole kurulum scripti, `SELECT DATABASE()` ve `information_schema.tables` sayımı | PASSED (kullanıcı bildirimi) | `gamehub_task001_test`, 14 tablo; hata bildirilmedi |
| `information_schema.table_constraints` sayımı | PASSED | Ekran görüntüsü: 12 CHECK, 20 FK, 14 PK, 12 UNIQUE |
| İlk 7 negatif INSERT IGNORE ve ROLLBACK | FAILED (test raporlayıcısı) | MySQL 7 beklenen kısıt uyarısını verdi ve 0 test kullanıcısı kaldı; `ROW_COUNT()` temelli özet yanlış `FAIL` üretti, test düzeltildi |
| Düzeltilmiş `database/tests/TASK-001-constraints.sql` DBeaver'da Alt+X | PASSED (kullanıcı bildirimi) | 7 sonuç PASS, `test_users_after_rollback=0` |

## Veri/şema ve güvenlik etkisi

Orijinal SQL dosyaları değiştirilmedi. DDL yalnız yeni `gamehub_task001_test` şemasında çalıştırıldı; mevcut `gamehub` üzerinde DDL veya veri değişikliği yapılmadı. Test kullanıcısı sayısı ilk deneme sonunda 0 doğrulandı. Bağlantı `root` ile yapıldı; uygulama kullanıcı hesabı için uygun değildir.

## Bilinen sorunlar ve devam adımı

- İlk `ROW_COUNT()` tabanlı kontrol güvenilmezdi; dosyada artık doğrudan tablo durumu sayılıyor. Bu testler şema kısıtlarını doğrular; uygulama transaction/yarış davranışını kanıtlamaz.
- OPEN-01 oturum kuralı TASK-003 kararı olmadan uygulanmamalı.
