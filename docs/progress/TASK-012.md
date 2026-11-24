# TASK-012 — Publisher/admin işlevleri ve komisyon ayarları

- **Durum:** DONE (izole MySQL dahil tüm testler geçti; merge kullanıcı onayına bağlı — bakiye yükleme ve komisyon ayarı içerir)
- **Uygulayan / tarih:** Yunus (Claude Code yardımıyla); 2026-11-24
- **İlgili plan ve karar:** `docs/plans/03-market-admin.md` TASK-012; `docs/interfaces.md` §3 (`PublisherSummary`, `PublisherStats`, `AdminUser`, `CommissionSettings`, `GameDetail`), §4 (publisher ve admin uçları); D-04, D-16, D-20
- **Branch / commit / PR:** `feature/TASK-012-publisher-admin`; commit `05f1144`; [PR #16](https://github.com/YunusEmre113/gamehub-bil372/pull/16)

## Yapılan işler

- [x] Yayıncı: `GET /api/publishers/mine`; `GET /api/publishers/{id}/games` (INACTIVE dahil, `game_id ASC`); `POST /api/publishers/{id}/games` (201, varsayılan ACTIVE); `PATCH /api/publishers/{id}/games/{gameId}` (`title, description, price, coverUrl, status, genreIds`; en az bir alan); `GET /api/publishers/{id}/stats` (`game_purchases` üzerinden, ledger kullanılmaz).
- [x] Yayıncı yetkisi: her yayıncıya özel uçta önce `PublisherOwnership.requireOwner` (başkasının yayıncısı/oyunu → 404, varlık doğrulanmaz). PATCH önce tüm alanları doğrular, sonra `games` satırını `FOR UPDATE` kilitler (oyun alımıyla aynı ilk kilit).
- [x] Admin: `GET /api/admin/users` (`q` kullanıcı adı/e-postada, LIKE kaçışlı); `PATCH /api/admin/users/{id}` (`loginEnabled`); `POST /api/admin/topups` (201); `GET /api/admin/commissions`; `PATCH /api/admin/commissions/{GAME|MARKET}`.
- [x] Admin kuralları: SYSTEM hiçbir şekilde değiştirilemez ve demo bakiye alamaz; admin kendi hesabını kapatamaz; son etkin admin kapatılamaz (etkin admin satırları `FOR UPDATE` ile kilitlenir) → 409 `CONFLICT`.
- [x] Demo bakiye: mevcut `WalletPosting` ile tek `DEMO_TOPUP` hareketi, `actor_user_id` = işlemi yapan admin; tutar 0.01–9999999999.99, bakiye üst sınırı `WalletPosting`'te.
- [x] Komisyon: oran 0.00–100.00 iki ondalıklı metin, `platform_settings.setting_value` kanonik `"12.50"` biçiminde yazılır; yalnız yeni satışları etkiler (eski alım/ilanlar kendi snapshot'ını korur).
- [x] Ortak sıkı gövde doğrulayıcı `common/RequestFields` (JSON sayıları para/kimlik olarak kabul etmez, bilinmeyen alanları reddeder).
- [x] Frontend: `Publisher.jsx` (istatistik, oyun listesi, satışa aç/kaldır, fiyat güncelle, yeni oyun + türler) ve `Admin.jsx` (komisyonlar, demo bakiye, kullanıcı arama ve aç/kapat). Yalnız `publisherIds` olan veya `isAdmin` kullanıcıda görünür; asıl yetki sunucudadır.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `backend/.../publisher/PublisherRepository.java`, `PublisherService.java`, `PublisherController.java` | `ownedBy`, `games`, `insertGame`, `lockGamePublisher`, `update*`, `replaceGenres`, `stats` | Yayıncı işlevleri |
| `backend/.../admin/AdminRepository.java`, `AdminService.java`, `AdminController.java` | `users`, `lockEnabledAdmins`, `lockUser`, `setLoginEnabled`, `updateSetting`, `topup`, `setCommission` | Admin işlevleri |
| `backend/.../common/RequestFields.java` | `money`, `rate`, `id`, `text`, `ids`, `onlyKeys` | Ortak gövde doğrulama |
| `backend/.../catalog/CatalogRepository.java`, `CatalogService.java` | `game`, `countExistingGenres`, `anyStatusDetail`, `summary` | Durumdan bağımsız detay (yayıncı görünümü) |
| `backend/.../wallet/WalletRepository.java`, `WalletDirectory.java` | `lastEntryId` (yalnız okuma) | Demo bakiye yanıtındaki `entryId`; posting mantığı değişmedi |
| Testler: `admin/AdminHttpTest`, `admin/AdminMySqlIntegrationTest`, `publisher/PublisherHttpTest`, `publisher/PublisherMySqlIntegrationTest` + 7 HTTP testinde 2 yeni mock | — | Yetki, doğrulama, gerçek DB davranışı |
| `frontend/src/Publisher.jsx`, `Admin.jsx`, `PublisherAdmin.test.jsx`, `App.jsx` | — | Ekranlar |

## Kabul kriterleri

- [x] Publisher scope: yalnız sahip yönetir; başkası 404
- [x] Admin hesap aç/kapat, demo topup, iki komisyon ayarı
- [x] SYSTEM sıradan oyuncuya çevrilemez, bakiye alamaz
- [x] Normal kullanıcı admin uçlarına erişemez (401/403)
- [x] Basit ama gerçek API ile çalışan ekranlar ve testleri

## Test/kanıt

| Komut veya gözlem | Durum (PASSED/FAILED/NOT_RUN) | Sonuç/kanıt |
|---|---|---|
| `..\.tools\apache-maven-3.9.11\bin\mvn test -B` (`backend/`, izole `gamehub_task001_test`, test hesabı; parola yalnız ortam değişkeni) — 2026-11-24 | PASSED | 120 test, 0 failure/error, 0 skipped. Yeni: `AdminHttpTest` 3, `AdminMySqlIntegrationTest` 6, `PublisherHttpTest` 4, `PublisherMySqlIntegrationTest` 5 |
| Yayıncı MySQL kapsamı | PASSED | Yalnız kendi yayıncıları; oluşturulan oyun ACTIVE + türler (tekrarlı tür tekilleşir) ve herkese açık katalogda; güncelleme (ad, fiyat, açıklama silme, INACTIVE, türler) → katalogdan düşer ama yayıncı listesinde kalır, tekrar ACTIVE olunca döner; başka yayıncının oyunu `NOT_FOUND` ve değişmez; bilinmeyen tür `VALIDATION_ERROR` ve oyun eklenmez; istatistik 2 satış/20.00/14.00, fiyat değişikliği eski satışı değiştirmez |
| Admin MySQL kapsamı | PASSED | Arama/sayfalama ve `%` kaçışı; oyuncu ve ikinci admin kapat/aç; kendi hesabı ve SYSTEM `CONFLICT`, SYSTEM `login_enabled` değişmez; demo bakiye 25.50 + 10.00 = 35.50, `DEMO_TOPUP` hareketi doğru cüzdan ve `actor_user_id`; SYSTEM'e bakiye `CONFLICT`, bilinmeyen kullanıcı `NOT_FOUND`; komisyon `"12.50"` yazılır ve `CommissionRates.gameRate()` aynı değeri okur |
| Test sonrası `platform_settings` ve kalıntı sorgusu | PASSED | Oranlar 30.00/30.00 (rollback), `u12%`/`a12%` kullanıcı 0 |
| `npm test -- --run` (`frontend/`) | PASSED | 5 dosya, 19 test (PublisherAdmin 3) |
| `npm run build` (`frontend/`) | PASSED | — |
| Tarayıcıda elle uçtan uca | NOT_RUN | TASK-018 |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok. Admin rotası `SecurityConfig`'te DB tabanlı kontrol + controller'da `requireAdmin()`; yayıncı uçlarında sahiplik sunucuda. DTO'lar parola hash'i içermez. Demo bakiye gerçek ödeme değildir.

## Bilinen sorunlar ve devam adımı

- Cüzdan modülüne (Murat, TASK-006) yalnız okuma amaçlı `WalletDirectory.lastEntryId` eklendi; `WalletPosting` davranışı değişmedi. Murat'ın bilgisine sunulmalı.
- "Son etkin admin" kuralı pratikte "kendi hesabını kapatamaz" kuralıyla birlikte tetiklenir (işlemi yapan admin her zaman etkindir); savunma amaçlı kilitli kontrol yine de var.
- INACTIVE yayıncının oyunları için ayrı kural yok (TASK-007/008 açık noktası); karar verilmedi.
- Sonraki: TASK-018 (uçtan uca entegrasyon, ortak).
