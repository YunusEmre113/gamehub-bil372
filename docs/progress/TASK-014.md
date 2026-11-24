# TASK-014 — MySQL view + GRANT/REVOKE ve yetki kanıtları

- **Durum:** DONE
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** `docs/plans/04-academic-db.md` TASK-014; R-06, R-11
- **Branch / commit / PR:** `feature/TASK-014-views-grants` / NOT_AVAILABLE / NOT_AVAILABLE

## Yapılan işler

- [x] 3 view: `v_game_sales_summary`, `v_market_trade_history`, `v_wallet_reconciliation` (`database/views/views.sql`, `CREATE OR REPLACE`, e-posta/parola hash'i yok).
- [x] View'lar izole `gamehub_synth` üzerinde oluşturuldu ve sorgulandı.
- [x] Rol/GRANT/REVOKE scripti hazır (`database/security/roles_and_grants.sql`): `gamehub_app_role` (DML, ledger append-only, satın alma/trade immutable, DDL yok), `gamehub_report_role` (yalnız view SELECT).
- [x] Doğrulama scriptleri hazır (`verify_app.sql`, `verify_report.sql`).
- [x] Roller root ile (Murat'ın oturumunda) kuruldu; pozitif/negatif denemeler çalıştırıldı.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `database/views/views.sql` | 3 view | R-11 |
| `database/security/roles_and_grants.sql` | 2 rol, 2 demo hesap, GRANT/REVOKE | R-06 |
| `database/security/verify_app.sql`, `verify_report.sql` | etiketli +/- denemeler | R-06 kanıtı |

## Kabul kriterleri

- [x] En az 1–3 anlamlı view
- [x] Role/privileges gerçekten uygulandı
- [x] Güvenli positive/negative test çıktısı
- [x] Rapor örneği (aşağıdaki çıktılar rapora alınabilir)

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `mysql ... gamehub_synth < database/views/views.sql` | PASSED | 3 view oluştu |
| `v_game_sales_summary`: 500 oyun, SUM(purchases)=100000 (game_purchases ile aynı) | PASSED | tutarlı |
| `v_market_trade_history`: 40000 satır | PASSED | |
| `v_wallet_reconciliation`: 5100 cüzdan, 0 uyumsuzluk | PASSED | ledger = bakiye |
| `roles_and_grants.sql` (root, Murat) | PASSED | roller + `gamehub_app_demo` / `gamehub_report_demo` oluştu |
| `verify_app.sql` (app hesabı) | PASSED | POS: SELECT users 5000 satır, UPDATE wallets ok. NEG (hepsi ERROR 1142): UPDATE/DELETE wallet_entries, DELETE game_purchases, DROP TABLE, CREATE TABLE reddedildi |
| `verify_report.sql` (rapor hesabı) | PASSED | POS: v_game_sales_summary 500, v_market_trade_history 40000, mismatches 0. NEG (ERROR 1142): SELECT users, SELECT wallets, UPDATE view, INSERT games reddedildi |

## Veri/şema ve güvenlik etkisi

Yalnız izole `gamehub_synth`'e view eklendi; tablo/veri değişmedi. `gamehub`/test DB'ye dokunulmadı. Parolalar `CHANGE_ME`.

## Bilinen sorunlar ve devam adımı

- Demo hesap parolaları repoda yok (`CHANGE_ME`). Gerçek DB'ye (`gamehub`) uygulama ayrı onay ister; script `gamehub_synth` şema adını sabit kullanır.
