# TASK-018 — Entegrasyon, concurrency, demo smoke (Murat payı)

- **Durum:** DONE (Murat payı tamam: testler, temiz kurulum ve GRANT doğrulaması; Yunus payı [TASK-018-yunus.md](TASK-018-yunus.md) ile tamamlandı, 2026-11-27)
- **Uygulayan / tarih:** Murat (Claude Code yardımıyla); 2026-11-25
- **İlgili plan ve karar:** `docs/plans/05-integration-delivery.md` TASK-018; D-17, D-21; `docs/testing-and-security.md` FIN matrisi
- **Branch / commit / PR:** `feature/TASK-018-integration-murat`

## Yapılan işler

- [x] FIN-11 için yeni test: `MarketTradeMySqlIntegrationTest.crossedConcurrentTradesOnTheSameWalletsNeitherDeadlockNorDoubleDebit` — iki kullanıcı birbirinden aynı anda satın alır (aynı iki cüzdan + SYSTEM cüzdanı), 15 tur; deadlock yok, 30 trade, 90 ledger satırı, toplam para korunur, ledger = bakiye.
- [x] Murat payındaki FIN maddelerinin mevcut testlerle eşlemesi (aşağıda) ve hepsinin gerçek MySQL'de koşturulması.

## FIN eşlemesi (Murat payı)

| FIN | Kanıt (test) | Durum |
|---|---|---|
| FIN-05 | `MarketTradeMySqlIntegrationTest.twoConcurrentBuyersProduceExactlyOneTrade` | PASSED |
| FIN-06 | `MarketTradeMySqlIntegrationTest.ruleViolationsAreRejectedWithoutChanges` (kendi ilanı → `CONFLICT`, etki yok) | PASSED |
| FIN-07 | `MarketListingMySqlIntegrationTest.foreignAndMissingItemsAreNotFoundAndNothingIsInserted` + `MarketHttpTest.foreignOrMissingItemIs404AndExistingActiveListingIs409`, `cancelRulesAreEnforced` (yabancı iptal → 403 `FORBIDDEN`) | PASSED |
| FIN-08 | `MarketTradeMySqlIntegrationTest.failureAfterPostingRollsBackTradeLedgerBalancesAndOwnership`; `WalletPostingMySqlIntegrationTest.failureAfterPostingRollsBackBalancesAndEntries` | PASSED |
| FIN-09 (topup) | `AdminMySqlIntegrationTest.topupWritesDemoLedgerEntryAndBalance`, `topupRejectsSystemAndUnknownUsers`; `AdminHttpTest.anonymousAndNonAdminAreRejected` (normal kullanıcı 403) | PASSED |
| FIN-10 (pazar) | `MarketTradeMySqlIntegrationTest.settingChangeAfterListingDoesNotAffectTheLockedRate` | PASSED |
| FIN-11 | yeni `crossedConcurrentTradesOnTheSameWalletsNeitherDeadlockNorDoubleDebit` (+ D-17 artan wallet ID kilit sırası) | PASSED |

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `mvn test -B` (`backend/`, izole `gamehub_task001_test`, test hesabı; ortam `.env`'den) — 2026-11-25 | PASSED | 121 test, 0 failure/error, 0 skipped (önceki 120 + FIN-11) |
| `npm test -- --run` (`frontend/`) | PASSED | 5 dosya, 19 test |
| `npm run build` (`frontend/`) | PASSED | build tamam |
| Temiz kurulum: yeni boş `gamehub_clean_check` (root, Murat'ın terminalinde) + `schema.sql` (DB adı değiştirilmiş kopya) + `demo_seed.sql` iki kez (`mysql ... -e "source ..."`) — 2026-11-25 | PASSED (kullanıcı çıktısı) | Sayımlar iki çalıştırmada aynı: users 9, wallets 11, games 6, inventory_items 12, wallet_entries 5; seed idempotent, temiz kurulum tekrarlanabilir |
| GRANT/REVOKE yeniden doğrulama: `verify_app.sql` (`gamehub_app_demo`) ve `verify_report.sql` (`gamehub_report_demo`) `gamehub_synth` üzerinde, stdin ile `--force` (Murat'ın terminalinde) — 2026-11-25 | PASSED (kullanıcı çıktısı) | app POS: SELECT users 5000, UPDATE wallets ok; app NEG hepsi ERROR 1142: UPDATE/DELETE wallet_entries, DELETE game_purchases, DROP TABLE, CREATE TABLE. report POS: v_game_sales_summary 500, v_market_trade_history 40000, v_wallet_reconciliation uyumsuzluk 0; report NEG hepsi ERROR 1142: SELECT users, SELECT wallets, UPDATE via view, INSERT games. Not: `mysql -e "source ..."` ilk hatada durur; tam sonuç için stdin yönlendirme gerekir |

## Veri/şema ve güvenlik etkisi

Şema değişmedi. Yeni test yalnız `gamehub_task001_test`'te geçici satır üretir, `finally` bloğunda siler; SYSTEM cüzdanı geçici kullanıcıya yönlendirilir.

## Bilinen sorunlar ve devam adımı

- Murat payının tüm maddeleri kanıtlandı. Görev `DONE` için Yunus payı (FIN-01..04, auth, katalog, kütüphane, publisher/admin E2E demo smoke) bekleniyor.
- Yunus payı (FIN-01..04, auth, katalog, kütüphane, publisher/admin E2E demo smoke) ayrı doğrulanacak; görev `DONE` ancak ikisi bitince olur.
