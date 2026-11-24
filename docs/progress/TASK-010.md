# TASK-010 — Envanter ve sabit fiyatlı ilan oluşturma/iptal

- **Durum:** DONE (kabul kriterleri karşılandı, zorunlu testler PASSED; merge incelemesi bekleniyor)
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** `docs/plans/03-market-admin.md` TASK-010; D-14, D-17; OPEN-03
- **Branch / commit / PR:** `feature/TASK-010-inventory-listing`; PR: https://github.com/YunusEmre113/gamehub-bil372/pull/9

## Yapılan işler

- [x] `market/MarketRepository`: tüm `inventory_items` / `item_types` / `market_listings` SQL'i (market modülü).
- [x] `market/MarketService`: `inventory`, `activeListings`, `createListing`, `cancelListing` (`@Transactional`). Kilit sırası D-17: `inventory_items` → ACTIVE `market_listings`; kilitten sonra sahiplik/durum tekrar doğrulanır. Pazar komisyonu `CommissionRates.marketRate()` ile ilan anında `commission_rate_locked`'a yazılır. `uq_market_listings_one_active` ihlali (`DuplicateKeyException`) de 409 `CONFLICT` olur.
- [x] `market/MarketController`: `GET /api/inventory`, `GET /api/market/listings` (ACTIVE, `created_at DESC, listing_id DESC`, `gameId?` filtresi, herkese açık), `POST /api/market/listings` (201), `POST /api/market/listings/{id}/cancel` (204).
- [x] Doğrulama: fiyat tam iki ondalıklı string, 0.01–9999999999.99 (JSON number reddedilir); ID'ler ondalık string; aksi `400 VALIDATION_ERROR`.
- [x] Hata semantiği: başkasının/olmayan eşya → 404 `NOT_FOUND` (özel envanter gizlenir); zaten ACTIVE ilan → 409 `CONFLICT`; başkasının ilanını iptal → 403 `FORBIDDEN`; ACTIVE olmayanı iptal → 409 `LISTING_NOT_ACTIVE`; olmayan ilan → 404.
- [x] Frontend: `api.js` (CSRF'li fetch istemcisi), `Market.jsx` (envanter + pazar, ilan ver / iptal), `App.jsx` (giriş + Market), `Market.test.jsx`.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon | Neden |
|---|---|---|
| `backend/.../market/MarketRepository.java` | `lockItemOwner`, `lockActiveListingId`, `insertListing`, `lockListing`, `markCancelled`, `activeListings` | Market SQL'i |
| `backend/.../market/MarketService.java` | `createListing`, `cancelListing`, `parsePrice`, `parseId` | İş kuralları, kilit sırası |
| `backend/.../market/MarketController.java` | 4 uç nokta | API (interfaces.md §4) |
| `GameHubApplicationTest`, `AuthHttpTest`, `WalletHttpTest` | `@MockitoBean MarketRepository` | DataSource'suz bağlam testleri yeni repo'yu kurabilsin (tek satır) |
| `frontend/src/api.js`, `Market.jsx`, `App.jsx`, `Market.test.jsx` | — | Envanter/Pazar ekranı |

## Kabul kriterleri

- [x] seed item görünür (envanter `GET /api/inventory`, yalnız kendi eşyaları)
- [x] owner/status kontrolü; tek ACTIVE listing (servis kontrolü + DB unique, gerçek eşzamanlı testle)
- [x] UI/API testleri

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `cd backend; mvn test` (`.env` yüklü, `gamehub_task001_test`) | PASSED | 62 test, 0 failure, 0 error, 0 skipped. Yeni: MarketHttpTest 8, MarketListingMySqlIntegrationTest 4 |
| Gerçek MySQL: ilan oluştur/iptal, kilitli oran, tekrar ilan, yabancı eşya 404, fiyat sınırları (0.01 ve 9999999999.99) | PASSED | `MarketListingMySqlIntegrationTest` |
| Gerçek MySQL: 6 eşzamanlı ilan isteği → 1 ACTIVE, 5 × `CONFLICT` | PASSED | `concurrentListingOfTheSameItemCreatesExactlyOneActiveListing` |
| `cd frontend; npm test` | PASSED | 2 dosya, 5 test |
| `cd frontend; npm run build` | PASSED | vite build tamam |
| Tarayıcıda uçtan uca çalıştırma (gerçek backend + frontend) | NOT_RUN | Yalnız birim/entegrasyon testleri; elle demo TASK-018 |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok, constraint gevşetilmedi. Entegrasyon testi verisini kendi unique adlarıyla oluşturup `finally` içinde siler (eşzamanlılık testi commit'li veri gerektirdiği için rollback'li transaction kullanılmaz). Aktör her zaman `CurrentActor`'dan; istek gövdesinde kullanıcı kimliği yok. `GET /api/market/listings` mevcut `SecurityConfig`'te zaten `permitAll`.

## Bilinen sorunlar ve devam adımı

- Başkasının envanter eşyası için 404 (gizleme), başkasının *ilanını* iptal için 403 seçildi (ACTIVE ilanlar zaten herkese görünür); `interfaces.md` "403/404" payına izin veriyor, değişiklik tek yerde.
- Ekran için `/api/auth/me` + login kullanıldı; kayıt/katalog ekranları Yunus'un kapsamında.
- Sonraki: TASK-011 (pazar satın alma) `lockItemOwner` → `lockListing` → `WalletPosting.lockWallets` sırasını bu repo üzerinden sürdürür.
