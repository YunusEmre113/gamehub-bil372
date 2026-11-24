# TASK-011 — Pazaryeri satın alma

- **Durum:** DONE (kabul kriterleri karşılandı, zorunlu testler PASSED; #9 merge sonrası merge edilmeli)
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** `docs/plans/03-market-admin.md` TASK-011; D-16, D-17, D-20; OPEN-02, OPEN-03
- **Branch / commit / PR:** `feature/TASK-011-market-trade` (stacked: `feature/TASK-010-inventory-listing` / PR #9 üzerine); PR: https://github.com/YunusEmre113/gamehub-bil372/pull/10

## Yapılan işler

- [x] `market/MarketTradeService.purchase(buyerId, listingId)` (`@Transactional`): kilit sırası eşya → ilan → cüzdanlar (`WalletPosting.lockWallets`, alıcı/satıcı/SYSTEM artan id). Kilitlerden sonra ilan ACTIVE mi, satıcı hâlâ eşyanın sahibi mi, alıcı ≠ satıcı yeniden doğrulanır.
- [x] Aynı transaction'da: `market_trades` insert → `WalletPosting.postLocked(MARKET_TRADE)` 3 bacak (alıcı −fiyat, satıcı +payout, SYSTEM +komisyon) → ilan `SOLD` + `closed_at` → `inventory_items.owner_user_id = alıcı`.
- [x] Komisyon `listing.commission_rate_locked` ile `CommissionSnapshot` üzerinden (HALF_UP); ayarın sonradan değişmesi eski ilanı etkilemez.
- [x] `POST /api/market/listings/{id}/purchase` → `TradeReceipt` (201). Hatalar: olmayan ilan 404, ACTIVE değil/satıcı artık sahip değil 409 `LISTING_NOT_ACTIVE`, kendi ilanı 409 `CONFLICT`, yetersiz bakiye 409 `INSUFFICIENT_FUNDS`.
- [x] `MarketRepository`: `insertTrade`, `findTrade`, `markSold`, `transferItem` (sahiplik koşullu UPDATE).
- [x] Frontend: pazar listesinde başkasının ilanında "Satın al" düğmesi.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon | Neden |
|---|---|---|
| `backend/.../market/MarketTradeService.java` | `purchase`, `TradeReceipt` | Atomik trade |
| `backend/.../market/MarketRepository.java` | `insertTrade`, `findTrade`, `markSold`, `transferItem` | Trade SQL'i |
| `backend/.../market/MarketController.java` | `purchase` | Uç nokta |
| `backend/src/test/.../market/MarketTradeMySqlIntegrationTest.java` | 6 test | FIN-05/06/08/10 + kural ihlalleri |
| `backend/src/test/.../market/MarketHttpTest.java` | `purchaseRequiresLoginCsrfAndAValidListingId` | Auth/CSRF/ID doğrulama |
| `frontend/src/Market.jsx`, `Market.test.jsx` | `buyListing` | Satın al düğmesi |

## Kabul kriterleri

- [x] atomik trade, SOLD, owner transfer, 3 ledger hareketi
- [x] yarış testi (iki eşzamanlı alıcı → tek trade) ve rollback testi

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `cd backend; mvn test` (`.env` yüklü, `gamehub_task001_test`) | PASSED | 69 test, 0 failure/error/skip. Yeni: MarketTradeMySqlIntegrationTest 6, MarketHttpTest +1 |
| FIN-05: iki eşzamanlı alıcı, gerçek MySQL | PASSED | 1 `OK` + 1 `LISTING_NOT_ACTIVE`; 1 trade, 3 ledger kaydı, kaybeden bakiyesi değişmedi |
| FIN-06: 3 bacak, bakiye = ledger toplamı, alıcı yeniden ilan verebilir | PASSED | `purchaseMovesItemMoneyAndLedgerInOneTransactionAndBuyerCanRelist` |
| FIN-08: `markSold` sonrası hata → tam rollback (trade, ledger, bakiye, sahiplik) | PASSED | `failureAfterPostingRollsBackTradeLedgerBalancesAndOwnership` (Mockito spy ile hata enjekte edildi) |
| FIN-10: ayar değişimi kilitli oranı etkilemez | PASSED | `settingChangeAfterListingDoesNotAffectTheLockedRate` (ayar test sonunda eski değere döndürülür) |
| Yetersiz bakiye → sıfır değişiklik | PASSED | `insufficientFundsLeavesEverythingUntouched` |
| `cd frontend; npm test` / `npm run build` | PASSED | 6 test / build tamam |
| Test sonrası izole DB kalıntı sorgusu | NOT_RUN | Testler kendi verisini `finally` içinde siler; ayrıca doğrulanmadı |
| Tarayıcıda elle uçtan uca | NOT_RUN | TASK-018 |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok, constraint gevşetilmedi. Aktör `CurrentActor`'dan. Testte SYSTEM cüzdanı geçici kullanıcı cüzdanıyla değiştirilir (`@MockitoSpyBean WalletDirectory`), seed hesaplarına dokunulmaz. Testler committed veri kullandığı için rollback'li transaction yerine fixture temizliği yapar.

## Bilinen sorunlar ve devam adımı

- Kendi ilanını satın alma 409 `CONFLICT` (interfaces.md durum kodunu belirtmiyor).
- Bu PR TASK-010'a bağlı (stacked); #9 merge edilince `main`'e rebase edilmeli.
- Sonraki: TASK-014 (view + GRANT/REVOKE); TASK-018'de elle demo ve çoklu-ilan yük/kilitlenme testi.
