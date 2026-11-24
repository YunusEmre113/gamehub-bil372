# TASK-006 — Wallet primitive, ledger ve finansal transaction çatısı

- **Durum:** DONE (kabul kriterleri karşılandı, zorunlu testler PASSED; merge incelemesi bekleniyor)
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** `docs/plans/02-core-features.md` §2; D-16, D-17, D-20; OPEN-02, OPEN-03
- **Branch / commit / PR:** `feature/TASK-006-wallet-posting`; PR: https://github.com/YunusEmre113/gamehub-bil372/pull/7

## Yapılan işler

- [x] `wallet/WalletPosting`: `lockWallets(ids)` (tekrarsız, artan `wallet_id`, her biri tekil PK `SELECT ... FOR UPDATE`) ve `postLocked(source, legs)` (çağıranın transaction'ında; `REQUIRES_NEW` yok; kilitlenmemiş wallet'a yazmayı reddeder).
- [x] Kurallar: oyun/pazar = tam 3 ayrı bacak, toplam 0; topup = tek bacak ≥ 0.01; sonuç bakiye < 0 → `409 INSUFFICIENT_FUNDS`; `DECIMAL(12,2)` üst sınırı aşılırsa `400 VALIDATION_ERROR`. Tüm doğrulama yazmadan önce; hata durumunda hiçbir satır yazılmaz.
- [x] `CommissionSnapshot.of(price, rate)`: `commission = price×rate/100` → `HALF_UP` 2 hane, `payout = price − commission` (19.99 × %30 → 6.00 / 13.99).
- [x] `CommissionRates`: `platform_settings` VARCHAR → `BigDecimal`, 0–100 ve 2 ondalık doğrulaması.
- [x] `WalletDirectory`: kullanıcı/yayıncı/SYSTEM (`username='SYSTEM'`, D-20) wallet id'leri; diğer modüller wallet SQL'i yazmaz.
- [x] `GET /api/wallet`, `GET /api/wallet/entries` (`created_at DESC, entry_id DESC`, `page`/`size`, yalnız kendi wallet'ı).
- [x] `common/`: `ApiFormats` (iki ondalıklı string, UTC `Z`), `PageResponse`, `PageParams` (page ≥ 0, size 1–100).
- [x] `application.properties`: `hikari.connection-init-sql=SET time_zone = '+00:00'` (interfaces.md "Zaman" kuralı).

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon | Neden |
|---|---|---|
| `backend/.../wallet/WalletPosting.java` | `lockWallets`, `postLocked`, `validateShape` | Kilitli bakiye + ledger yazımı |
| `backend/.../wallet/WalletRepository.java` | `lockBalance`, `updateBalance`, `insertEntry`, `entriesForUser`, `setting` | Tüm wallet SQL'i |
| `backend/.../wallet/CommissionSnapshot.java`, `CommissionRates.java` | `of`, `gameRate`, `marketRate` | Komisyon hesabı/oranlar |
| `backend/.../wallet/WalletDirectory.java`, `PostingSource.java`, `PostingLeg.java` | — | Çağrı sözleşmesi |
| `backend/.../wallet/WalletService.java`, `WalletController.java` | `view`, `entries` | Okuma API'si |
| `backend/.../common/*` | `ApiFormats`, `PageResponse`, `PageParams` | Ortak JSON/sayfalama kuralı |
| `GameHubApplicationTest`, `AuthHttpTest` | `@MockitoBean WalletRepository` | Yeni repo, DataSource'suz bağlam testleri için |

## Kabul kriterleri

- [x] kilitli bakiye, 3 hareket, komisyon snapshot, rollback ve BigDecimal testleri

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `cd backend; mvn test` (`.env` yüklü, `gamehub_task001_test`) | PASSED | 50 test, 0 failure, 0 skipped. Yeni: CommissionSnapshotTest 11, WalletPostingRulesTest 10, WalletHttpTest 4, WalletPostingMySqlIntegrationTest 9 |
| Gerçek MySQL: purchase/trade 3 bacak, ledger = bakiye, yetersiz bakiyede sıfır yazım, savepoint rollback | PASSED | `WalletPostingMySqlIntegrationTest` |
| Test sonrası izole DB kalıntı sorgusu | PASSED | users/wallets/wallet_entries/publishers = 0 |
| İki eşzamanlı alıcı / gerçek kilit çekişmesi | NOT_RUN | TASK-018 kapsamı; burada yalnız kilit sırası (mock) ve tek bağlantı davranışı test edildi |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok. Constraint gevşetilmedi (`ck_wallets_balance` DB'de hâlâ son savunma).

## Varsayımlar ve açık noktalar

- `INSUFFICIENT_FUNDS` HTTP durumu `docs/interfaces.md`'de açık yazılı değil; **409** kullanıldı. Yunus (008) ve TASK-011 buna güvenecek: yanlışsa tek yerden değişir (`WalletPosting.postLocked`).
- Kilit durumu transaction'a bağlı (`TransactionSynchronizationManager` kaynağı). Kısmi (savepoint) rollback'ten sonra aynı transaction'da posting yapılacaksa önce `lockWallets` yeniden çağrılmalı. Normal akışta tüm transaction rollback olur.
- Topup uç noktası/admin yetkisi TASK-012'nin (Yunus); burada yalnız `PostingSource.demoTopup`.
- Sonraki: TASK-008 (Yunus, alım) ve TASK-011 `lockWallets` → kayıt yaz → `postLocked` sırasını kullanır.
