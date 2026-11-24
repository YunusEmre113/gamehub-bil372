# TASK-005 — Güvenli demo başlangıç seed'leri ve wallet/bootstrap

- **Durum:** DONE (PR #6 merge edildi, 2026-11-24)
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** `docs/plans/01-foundation.md` adım 8; D-14, D-20; OPEN-07 (RESOLVED)
- **Branch / commit / PR:** `feature/TASK-005-demo-seed`; PR: https://github.com/YunusEmre113/gamehub-bil372/pull/6 (merge commit `0717616`)

## Yapılan işler

- [x] `database/seed/demo_seed.sql`: idempotent, DDL/DELETE/TRUNCATE içermeyen seed (`INSERT ... WHERE NOT EXISTS`, bakiye için ledger'dan türetilen `UPDATE`).
- [x] SYSTEM teknik hesabı (D-20): `username='SYSTEM'`, `login_enabled=FALSE`, eşleşmeyen hash, tam bir wallet.
- [x] admin, 5 demo oyuncu (alice…erin), 2 yayıncı sahibi; her kullanıcı ve yayıncı için tam bir wallet.
- [x] 5 tür, 6 oyun, tür eşlemeleri, 6 item_type, 12 tekil `inventory_items` kopyası (D-14).
- [x] Oyuncu bakiyesi 100.00, admin adına `DEMO_TOPUP` ledger kaydıyla; bakiye = ledger toplamı.
- [x] Envanter yalnız hiç kopyası olmayan item_type için; ledger yalnız hareketsiz wallet için eklenir. Tekrar çalıştırma sonraki pazar sahipliğini/bakiyesini ezmez.
- [x] README'ye seed çalıştırma ve "yalnız yerel demo parolası" notu; D-20 `docs/decisions.md`'ye.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `database/seed/demo_seed.sql` | 8 bölümlük seed | Yeni |
| `backend/src/test/java/edu/bil372/gamehub/seed/DemoSeedMySqlIntegrationTest.java` | `seedIsIdempotentAndCreatesTheExpectedActors`, `reseedDoesNotOverwriteLaterOwnershipOrBalances`, `systemCannotAuthenticateButDemoPlayerCan` | Gerçek izole MySQL testi; tek rollback'li transaction |
| `docs/decisions.md`, `docs/risks-and-open-questions.md`, `docs/tasks.md`, `README.md` | D-20, OPEN-07 RESOLVED, durum, seed notu | Kayıt |

## Kabul kriterleri

- [x] demo users/admin/SYSTEM, publisher wallet, başlangıç envanter kopyaları
- [x] tekrar çalıştırma stratejisi testli (iki çalıştırmada satır sayıları eşit)
- [x] SYSTEM login reddedilir; her aktörün tam bir wallet'ı var; ledger = bakiye

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `cd backend; mvn test` (`.env` yüklü, `gamehub_task001_test`) | PASSED | 16 test, 0 failure, 0 skipped (seed testleri 3/3) |
| Test sonrası izole DB sorgusu (users SYSTEM/admin/alice, games, inventory_items) | PASSED | Hepsi 0: seed satırı kalmadı (rollback) |
| Seed'in `gamehub` (gerçek geliştirme DB) üzerinde çalıştırılması | NOT_RUN | Onaylı değil; kullanıcı kendi komutuyla çalıştırır (README) |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok. Seed yalnız DML; düz parola repoda yok (yalnız BCrypt hash; demo parolası README'de "yerel demo" olarak belgelendi, Murat onayıyla). SYSTEM hash'i hiçbir parolayla eşleşmez.

## Bilinen sorunlar ve devam adımı

- Seed `gamehub`'a uygulanmadı; demo ortamı için kullanıcı çalıştırmalı.
- Bakiye `balance = SUM(ledger)` ile türetilir; ileride seed yeniden çalışsa bile invariant korunur.
- Sonraki: TASK-006 (wallet/ledger), TASK-015, TASK-010 bu seed'e dayanır.
