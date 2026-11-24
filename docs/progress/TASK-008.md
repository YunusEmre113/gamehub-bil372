# TASK-008 — Oyun satın alma (wallet + lisans)

- **Durum:** DONE (izole MySQL dahil tüm testler geçti; merge kullanıcı onayına bağlı — para/transaction PR'ı)
- **Uygulayan / tarih:** Yunus (Claude Code yardımıyla); 2026-11-24
- **İlgili plan ve karar:** `docs/plans/02-core-features.md` §4; `docs/interfaces.md` §1 (OPEN-02 para/yuvarlama, OPEN-03 kilit sırası), §3 (`PurchaseReceipt`, `WalletPosting`, `GamePurchase`), §4 (`POST /api/games/{gameId}/purchase`); D-03, D-16, D-17, D-20
- **Branch / commit / PR:** `feature/TASK-008-game-purchase`; commit `a1f3f09`; [PR #13](https://github.com/YunusEmre113/gamehub-bil372/pull/13)

## Yapılan işler

- [x] `POST /api/games/{gameId}/purchase` (giriş + CSRF; alıcı session'dan, fiyat/oran DB'den; boş gövde) → 201 `PurchaseReceipt`.
- [x] Tek `@Transactional` işlem, kilit sırası (D-17): `games` satırı `FOR UPDATE` → alıcı, yayıncı ve SYSTEM cüzdanları `WalletPosting.lockWallets` ile artan ID → `game_purchases` kaydı → `WalletPosting.postLocked` ile 3 `GAME_PURCHASE` hareketi (alıcı −fiyat, yayıncı +pay, SYSTEM +komisyon; toplam 0).
- [x] Komisyon `CommissionSnapshot.of(price, CommissionRates.gameRate())` (HALF_UP, pay = fiyat − komisyon); oran ve fiyat `game_purchases` satırına snapshot.
- [x] Kilitten sonra kontroller: oyun yok/INACTIVE → 404 `NOT_FOUND`; zaten sahip → 409 `ALREADY_OWNED` (yarışta UNIQUE `uq_game_purchases_user_game` ihlali de `ALREADY_OWNED`'a çevrilir); yetersiz bakiye → 409 `INSUFFICIENT_FUNDS` (TASK-006 `WalletPosting`). Her hata tüm işlemi geri alır.
- [x] Ücretsiz oyun (0.00) yine lisans + üç sıfır hareket üretir (sözleşme §2).
- [x] Katalog detayında "Satın al" butonu (yalnız girişli kullanıcı), sonuç ve hata mesajları.
- [x] TASK-006 `WalletPosting`/`CommissionSnapshot` kodu (incelemesiz merge edilmişti) bu iş için okundu: kilit sırası, negatif bakiye reddi, 3 bacak/toplam 0 kuralı ve HALF_UP sözleşmeyle uyumlu; değişiklik yapılmadı.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `backend/src/main/java/edu/bil372/gamehub/purchase/GamePurchaseRepository.java` | `lockGame` (`SELECT ... FOR UPDATE`), `owns`, `insertPurchase`, `findPurchase` | Oyun kilidi ve `game_purchases` SQL'i |
| `backend/src/main/java/edu/bil372/gamehub/purchase/GamePurchaseService.java` | `purchase`, `PurchaseReceipt` | Atomik alım akışı |
| `backend/src/main/java/edu/bil372/gamehub/purchase/GamePurchaseController.java` | `POST /api/games/{gameId}/purchase` | REST ucu (`anyRequest().authenticated()` + CSRF zaten geçerli) |
| `backend/src/main/java/edu/bil372/gamehub/catalog/CatalogService.java` | `parseId` → `public` | Path ID doğrulamasının yeniden kullanımı |
| `backend/src/test/java/edu/bil372/gamehub/purchase/GamePurchaseMySqlIntegrationTest.java` | 8 test | Gerçek DB: bakiye/ledger, rollback, yarış |
| `backend/src/test/java/edu/bil372/gamehub/purchase/GamePurchaseHttpTest.java` | 3 test | 401/CSRF, session kimliği, hata gövdesi |
| 5 DataSource'suz HTTP testi | `@MockitoBean GamePurchaseRepository` | Yeni bean'in mock'lanması |
| `frontend/src/Catalog.jsx`, `frontend/src/Catalog.test.jsx`, `frontend/src/App.jsx` | `GameDetail.buy`, `PURCHASE_ERRORS` | Satın alma butonu ve testleri |

## Kabul kriterleri

- [x] Atomik alım (lisans + 3 ledger + bakiyeler tek transaction)
- [x] Duplicate alım reddi (sıralı ve eşzamanlı)
- [x] Yetersiz bakiye reddi, hiçbir şey yazılmaz
- [x] Yayıncı ve SYSTEM kredisi doğru, ledger toplamı bakiyeye eşit
- [x] Negatif testler (INACTIVE/olmayan oyun, posting sonrası hata rollback)

## Test/kanıt

| Komut veya gözlem | Durum (PASSED/FAILED/NOT_RUN) | Sonuç/kanıt |
|---|---|---|
| `..\.tools\apache-maven-3.9.11\bin\mvn test -B` (`backend/`, `GAMEHUB_DB_URL=jdbc:mysql://localhost:3306/gamehub_task001_test`, izole test hesabı; parola yalnız ortam değişkeni) — 2026-11-24 | PASSED | 92 test, 0 failure/error, 0 skipped. Yeni: `GamePurchaseMySqlIntegrationTest` 8/8, `GamePurchaseHttpTest` 3/3 |
| `GamePurchaseMySqlIntegrationTest` kapsamı | PASSED | 19.99 × %30 → 6.00/13.99 ve bakiyeler 30.01/13.99/6.00; ikinci alım `ALREADY_OWNED`; yetersiz bakiye ve posting sonrası simüle hata → 0 purchase/0 hareket, bakiyeler aynı; INACTIVE → `NOT_FOUND`; 0.00 oyun → 3 sıfır hareket; **aynı kullanıcı 2 eşzamanlı istek → 1 OK + 1 `ALREADY_OWNED`, tek tahsilat**; **2 farklı kullanıcı eşzamanlı → ikisi OK, yayıncı 27.98, SYSTEM 12.00**; her testte ledger toplamı = bakiye |
| `mysql.exe` ile test sonrası kalıntı sorgusu (`users LIKE 'p8\_%'`, `games LIKE 'c7%'`) | PASSED | 0 / 0 |
| `npm test -- --run` (`frontend/`) | PASSED | 3 dosya, 12 test (Catalog 6) |
| `npm run build` (`frontend/`) | PASSED | — |
| Tarayıcıda elle uçtan uca | NOT_RUN | TASK-018 |

Not: Eşzamanlılık testleri iki iş parçacığıyla tek seferlik çalıştı; yük/tekrarlı stres testi değildir.

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok. Testler `platform_settings` ve seed hesaplarına dokunmaz (oran ve SYSTEM cüzdanı spy ile test kullanıcısına yönlendirilir; fixture `finally` içinde silinir). Kimlik session'dan; client fiyat/komisyon gönderemez. Yeni bağımlılık yok.

## Bilinen sorunlar ve devam adımı

- **Onay bekleyen sözleşme notu:** `INSUFFICIENT_FUNDS` için HTTP **409** TASK-006'da seçildi ve burada da kullanılıyor; `docs/interfaces.md` kodu tanımlıyor ama durum kodunu açıkça yazmıyor. Onaylanırsa sözleşmeye tek satır eklenmeli.
- Oyun satırı kilidi aynı oyunun tüm alımlarını sıralar (onaylı D-17 tasarımı); popüler oyunda bekleme olabilir, ölçülmedi.
- Yayıncısı INACTIVE olan ACTIVE oyun satın alınabilir (TASK-007 ile aynı açık nokta; TASK-012'de karar).
- Sonraki: TASK-009 (kütüphane, Oyna/Durdur) `game_purchases` üzerine kurulur.
