# TASK-003 — ortak sözleşme önerisi v1

**Durum: PROPOSED, onay bekliyor.** Bu dosya uygulama kodu veya `docs/interfaces.md` için yürürlükteki sözleşme değildir. Kullanıcının TASK-003 onayından sonra `docs/decisions.md`, `docs/interfaces.md`, açık konular ve görev sahipleri güncellenecek. Orijinal SQL'e değişiklik önerilmez.

## 1. İş kuralları

| Konu | Önerilen kesin kural | Gerekçe / sınır |
|---|---|---|
| OPEN-01 açık oyun oturumu | Kullanıcı genelinde en fazla **bir** açık oturum. Başlatma işlemi `users` satırını `FOR UPDATE` ile kilitler, açık oturumları tekrar sorgular, sonra ekler. | Ara raporla uyumlu. Mevcut `open_purchase_id` UNIQUE yalnız satın alma bazında ikinci açık oturumu engeller; şema değişmez. |
| OPEN-02 para | `BigDecimal`; fiyat ve tutarlar iki ondalık, negatif değil. Oran `DECIMAL(5,2)` yüzde olarak 0–100. `commission = round(price × rate / 100, 2, HALF_UP)`; `payout = price − commission`. | İki pay fiyatı tam toplar. Örnek: 19.99 × %30 → komisyon 6.00, pay 13.99. Oyun oranı satın alma anında, pazar oranı ilan açılırken snapshot olur. Client komisyon/pay göndermez. |
| OPEN-03 kilit sırası | Oyun alımı: oyun satırı, sonra etkilenen cüzdanlar `wallet_id` artan sırada. Pazar ilan açma/iptal/alma: önce `inventory_items` satırı, sonra mevcutsa `market_listings` satırı, en son cüzdanlar `wallet_id` artan sırada. İlanı bulmak için ilk kilitsiz okuma yapılabilir; kilitler alındıktan sonra durum/sahiplik tekrar doğrulanır. | Aynı kaynaklara dokunan akışların sırası ortak olur. Wallet kilitleri ayrı tekil PK sorgularıyla artan sırada alınır; sorgu sırasının otomatik kilit sırası olduğu varsayılmaz. Deadlock olursa tüm transaction rollback; yalnız güvenli/idempotent akışta sınırlı tekrar. Gerçek eşzamanlı test TASK-018'de. |
| Zaman | DB bağlantılarında session time zone `+00:00`. `DATETIME(6)` UTC kabul edilir; API UTC ISO-8601 `Z` döner. | `DATETIME` zaman dilimini kendi içinde saklamaz. |
| Oturum kurtarma | Açık oturum 8 saati aştığında normal oynama devam etmez; sunucu oturumu en fazla 8 saatlik süreyle kapatır. | Ara rapordaki 8 saat sınırı; tam recovery tetikleme anı ve yönetim ekranı TASK-009'da testle netleştirilecek. |

## 2. HTTP, güvenlik ve veri biçimi

- REST/JSON kökü `/api`; React geliştirmede Vite proxy ile aynı origin üzerinden çağırır. Üretimde de aynı origin veya eşdeğer güvenli reverse proxy önerilir. Wildcard CORS + credential yok.
- Spring Security sunucu oturumu; session cookie `HttpOnly`, HTTPS'de `Secure`, `SameSite=Lax`. `SYSTEM` giriş yapamaz. Kimlik client'ın gönderdiği ID'den değil session'dan gelir.
- `GET /api/auth/csrf` herkese açık; `{ "headerName": "X-CSRF-TOKEN", "token": "..." }`. Değiştiren tüm istekler bu header'ı gönderir. Giriş ve çıkıştan sonra yeni token alınır. Token session'a bağlıdır; session cookie JavaScript'e açılmaz.
- JSON'da tüm MySQL `BIGINT` kimlikleri ondalık **string** (`"42"`), URL path kimlikleri de ondalık metindir. Böylece JavaScript sayı sınırında hassasiyet kaybı olmaz.
- Para ve oranlar iki ondalıklı **string** (`"19.99"`, `"30.00"`); JSON number/float kabul edilmez. Sunucu formatı ve aralığı doğrular. Timestamps UTC ISO-8601 `Z`, en fazla 6 kesir hanesi.
- Liste parametreleri `page` (0 tabanlı, varsayılan 0) ve `size` (varsayılan 20, en fazla 100). Liste yanıtı `{ "items": [...], "page": 0, "size": 20, "totalItems": 123 }`. Sıralama yalnız endpoint'in belgelenmiş seçeneklerinden seçilir; varsayılan sabit sıralama kullanılır.
- Hata gövdesi `{ "code": "INSUFFICIENT_FUNDS", "message": "...", "details": null }`; `details` yalnız alan doğrulama hatalarında alan→mesaj nesnesi olur. Hatalar: 400 doğrulama, 401 giriş yok, 403 yetki yok, 404 görünür olmayan/yok kaynak, 409 çakışma, 500 beklenmeyen hata. İç SQL/hata/stack bilgisi client'a verilmez.
- Paylaşılan hata kodları ilk sürüm: `VALIDATION_ERROR`, `UNAUTHENTICATED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`, `INSUFFICIENT_FUNDS`, `ALREADY_OWNED`, `SESSION_ALREADY_OPEN`, `LISTING_NOT_ACTIVE`, `INTERNAL_ERROR`.
- Temel input sınırları: `username` 3–60 karakter; `email` geçerli adres ve en fazla 254 karakter; `password` 8–72 UTF-8 byte; arama `q` en fazla 100 karakter. Oyun fiyatı 0.00–9999999999.99; ilan fiyatı ve topup 0.01–9999999999.99; oran 0.00–100.00. Para stringlerinde tam iki ondalık ve nokta ayırıcı zorunlu. DB sütun aralığını aşan değerler 400 döner.

## 3. DTO sözlüğü

`?` alanı nullable; diğer alanlar zorunlu. Tüm `Id` alanları string, `Amount`/`Price`/`Rate` alanları iki ondalıklı string, `At` alanları UTC ISO-8601 string.

| DTO | Alanlar |
|---|---|
| `UserSummary` | `userId`, `username`, `isAdmin` (boolean), `publisherIds` (string[]) |
| `GameSummary` | `gameId`, `title`, `price`, `publisherName`, `coverUrl?`, `status` (`ACTIVE`/`INACTIVE`) |
| `GameDetail` | `GameSummary` + `description?`, `genres` (`{genreId,name}[]`) |
| `PurchaseReceipt` | `purchaseId`, `gameId`, `pricePaid`, `commissionRate`, `commissionAmount`, `publisherPayout`, `purchasedAt` |
| `LibraryGame` | `gameId`, `title`, `purchaseId`, `purchasedAt`, `totalPlaySeconds` (nonnegative integer) |
| `PlaySession` | `sessionId`, `gameId`, `startedAt`, `endedAt?`, `durationSeconds?` |
| `InventoryItem` | `inventoryItemId`, `itemTypeId`, `gameId`, `name`, `rarity?`, `acquiredAt` |
| `MarketListing` | `listingId`, `inventoryItemId`, `itemTypeName`, `gameId`, `sellerId`, `price`, `commissionRateLocked`, `status`, `createdAt`, `closedAt?` |
| `TradeReceipt` | `tradeId`, `listingId`, `inventoryItemId`, `pricePaid`, `commissionRate`, `commissionAmount`, `sellerPayout`, `tradedAt` |
| `WalletView` | `balance` |
| `WalletEntry` | `entryId`, `entryType`, `amountDelta` (signed), `marketTradeId?`, `gamePurchaseId?`, `createdAt` |
| `PublisherSummary` | `publisherId`, `name`, `status` |
| `PublisherStats` | `publisherId`, `salesCount`, `grossRevenue`, `netRevenue` |
| `AdminUser` | `userId`, `username`, `email`, `loginEnabled`, `isAdmin`, `createdAt` |
| `CommissionSettings` | `gameRate`, `marketRate` |

Yanıtlarda `password_hash` yoktur. İstemcinin gönderdiği tutar/kimlik yalnız ilgili işlem girdisi olabilir; aktör kimliği ve mali snapshot sunucuda bulunur. `WalletPosting` çağıranın transaction'ına katılır, ayrı commit açmaz.

### Modüller arası servis sınırları

| Servis | Tek sorumluluk / davranış |
|---|---|
| `CurrentActor` | Session'dan aktif kullanıcı kimliğini ve admin/yayıncı sahipliğini üretir. `login_enabled=false` ve SYSTEM reddedilir; istemci `userId` alanı aktör belirlemez. |
| `PublisherOwnership` | `publisher_id` için `owner_user_id` eşitliğini sunucuda denetler; başka yayıncının oyununu/panelini yazdırmaz. |
| `CommissionSnapshot` | Oyun için satın alma anındaki, pazar için ilan açılışında kilitlenen oranı kullanır; yukarıdaki yuvarlama ile komisyon ve kalan payı hesaplar. |
| `WalletPosting` | Çağıranın `@Transactional` sınırında kalır; ilgili wallet satırlarını artan ID sırasıyla kilitler, yetersiz bakiye/negatif sonuçları reddeder, bakiye ve signed ledger kayıtlarını aynı işlemde yazar. Oyun/pazar alımında üç taraflı hareket; admin topup'ta tek pozitif hareket vardır. `REQUIRES_NEW` ve başka modülden keyfi wallet SQL'i yoktur. |
| `GamePurchase` / `MarketTrade` | Kaynağı kilitleyip durumu tekrar doğrular, `WalletPosting` çağırır, lisans veya mülkiyet ve satış kaydını aynı transaction'da tamamlar; kısmi commit yoktur. |

Java metot imzaları bu davranış sınırları içinde uygulama sırasında belirlenecek; frontend yalnız HTTP sözleşmesini bilir.

## 4. Endpoint önerisi

`Page<T>` yukarıdaki liste gövdesidir. Başarılı oluşturma 201; başarılı güncelleme 200; boş yanıt 204. İlan/satın alma gibi işlem uçlarında aynı isteğin tekrarında çift işlem yapılmaz, `409` döner.

| Yetki | Method + path | İstek → başarılı yanıt |
|---|---|---|
| Herkes | `GET /api/auth/csrf` | — → `{headerName,token}` |
| Herkes | `POST /api/auth/register` | `{username,email,password}` → `{userId,username}` (201); kayıt giriş yapmaz, user+wallet atomik oluşur |
| Herkes | `POST /api/auth/login` | `{username,password}` → `UserSummary`; server session oluşturur |
| Giriş | `POST /api/auth/logout` | — → 204; session sonlanır |
| Giriş | `GET /api/auth/me` | — → `UserSummary` |
| Herkes | `GET /api/genres` | — → `{items:[{genreId,name}]}` |
| Herkes | `GET /api/games` | `page,size,q?,genreId?` → `Page<GameSummary>`; yalnız ACTIVE |
| Herkes | `GET /api/games/{gameId}` | — → `GameDetail`; yalnız ACTIVE |
| Oyuncu | `POST /api/games/{gameId}/purchase` | boş gövde → `PurchaseReceipt` (201); fiyat sunucudan |
| Oyuncu | `GET /api/library` | `page,size` → `Page<LibraryGame>` |
| Oyuncu | `POST /api/games/{gameId}/sessions` | boş gövde → `PlaySession` (201) |
| Oturum sahibi | `POST /api/sessions/{sessionId}/stop` | boş gövde → `PlaySession` |
| Oyuncu | `GET /api/inventory` | `page,size` → `Page<InventoryItem>`; yalnız kendi eşyaları |
| Herkes | `GET /api/market/listings` | `page,size,gameId?` → `Page<MarketListing>`; yalnız ACTIVE |
| Eşya sahibi | `POST /api/market/listings` | `{inventoryItemId,price}` → `MarketListing` (201); oran sunucuda kilitlenir |
| Satıcı | `POST /api/market/listings/{listingId}/cancel` | boş gövde → 204 |
| Oyuncu (satıcı hariç) | `POST /api/market/listings/{listingId}/purchase` | boş gövde → `TradeReceipt` (201) |
| Giriş | `GET /api/wallet` | — → `WalletView`; yalnız kendi kullanıcı cüzdanı |
| Giriş | `GET /api/wallet/entries` | `page,size` → `Page<WalletEntry>`; yalnız kendi hareketleri |
| Yayıncı sahibi | `GET /api/publishers/mine` | — → `{items:PublisherSummary[]}` |
| Yayıncı sahibi | `GET /api/publishers/{publisherId}/games` | `page,size` → `Page<GameSummary>`; INACTIVE dahil |
| Yayıncı sahibi | `POST /api/publishers/{publisherId}/games` | `{title,description?,price,coverUrl?,genreIds:string[]}` → `GameDetail` (201), varsayılan ACTIVE |
| Yayıncı sahibi | `PATCH /api/publishers/{publisherId}/games/{gameId}` | izin verilen alanlardan en az biri: `title,description,price,coverUrl,status,genreIds` → `GameDetail` |
| Yayıncı sahibi | `GET /api/publishers/{publisherId}/stats` | — → `PublisherStats` |
| Admin | `GET /api/admin/users` | `page,size,q?` → `Page<AdminUser>` |
| Admin | `PATCH /api/admin/users/{userId}` | `{loginEnabled:boolean}` → `AdminUser`; SYSTEM etkilenmez |
| Admin | `POST /api/admin/topups` | `{targetUserId,amount}` → `{entryId,targetUserId,amount,balance}` (201); yalnız pozitif demo bakiye |
| Admin | `GET /api/admin/commissions` | — → `CommissionSettings` |
| Admin | `PATCH /api/admin/commissions/{kind}` | `kind=GAME|MARKET`, `{rate}` → `CommissionSettings`; eski snapshot'lar değişmez |

## 5. Ekip görev sahipliği önerisi

Sahiplik, uygulama ve rapor katkısını dengeleyen **başlangıç planıdır**; gerçek katkı ve iş yükü izlenerek iki kişinin onayıyla ayarlanır. Her PR karşı üye tarafından gözden geçirilir.

| Yunus liderliği | Murat liderliği | Ortak |
|---|---|---|
| TASK-004, 007, 008, 009, 012, 013, 016 | TASK-005, 006, 010, 011, 014, 015, 017 | TASK-003, 018, 019, 020 |

`TASK-006` wallet servisinin tek uygulama sahibi Murat; TASK-008 ve TASK-011 aynı onaylı `WalletPosting` davranışını kullanır. Her iki üye uygulama, DB tasarımı/testi ve rapora katılır. Bu atama kişinin gerçek çalışmasını veya öğretim elemanının eşit katkı değerlendirmesini peşinen kanıtlamaz.

## 6. Onaydan sonra yapılacaklar

1. Bu öneride kabul edilen maddeleri tarihli karar kaydıyla `docs/decisions.md` içine yaz.
2. `docs/interfaces.md` üst bilgisini yalnız kabul edilen kesin alanlarla `APPROVED v1` yap; OPEN-01/02/03/06 durumlarını güncelle.
3. `docs/tasks.md` sahiplik/durum ve `docs/progress/TASK-003.md` kanıtını tamamla; PR incelemesi sonrası birleştir.
4. Uygulama ve eşzamanlı testler daha sonraki görevlerde; bu belge test başarısı iddia etmez.

Teknik dayanak: [MySQL locking reads](https://dev.mysql.com/doc/refman/8.0/en/innodb-locking-reads.html), [MySQL deadlock yönetimi](https://dev.mysql.com/doc/refman/8.0/en/innodb-deadlocks-handling.html), [MySQL `DATETIME` ve zaman dilimi](https://dev.mysql.com/doc/refman/8.0/en/time-zone-support.html), [Spring Security CSRF/SPA](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html). Yukarıdaki kesin iş kuralları bu kaynakların doğrudan dayatması değil, GameHub için önerilen uygulama seçimleridir.
