# GameHub sözleşmeleri — TASLAK v0 (onay bekliyor)

**Önemli:** Kullanıcı REST/JSON/DTO yöntemini onayladı, **aşağıdaki tek tek endpoint path'lerini ve JSON alanlarını henüz onaylamadı**. Bu belge entegrasyon önerisidir. `TASK-003` ile kimlik/HTTP/DTO/para/oturum kuralları kararlaştırılıp durum `APPROVED v1` olmadan paralel modüller bunu değişmez kontrat saymamalı.

## 1. Genel HTTP kuralları (onaylı ilkeler)

- Kök yol `/api` (öneri); React yalnız REST JSON üzerinden erişir.
- Authentication oturumu HttpOnly session cookie, CSRF korunur; browser `credentials` ve kesin CORS/origin davranışı kurulumda doğrulanır.
- Server kimliği session'dan çıkarır; client'den userId gelirse bile yetki için kullanmaz.
- DTO ile yanıtı sınırla; `password_hash` hiçbir response'a girmez.
- Liste uçlarında `page`, `size`, filtre/sort (öneri) + toplam veya `hasNext`; server-side maksimum size tanımlanacak.
- Hata status: `400` invalid input, `401` unauthenticated, `403` forbidden, `404` absent, `409` conflict, uygun `5xx` server fault. `402` gibi rastgele durum kodu kullanma.
- Para transferi için `BigDecimal` ve hassas JSON temsili; varsayılan öneri `"100.00"` string. Kesin sözleşme `TASK-003` onayı.
- Zaman alanları ISO-8601; timezone ve MySQL `DATETIME(6)` dönüşüm standardı `TASK-003` onayı.

## 2. Öneri endpoint envanteri — DRAFT

| Alan | Method | Endpoint önerisi | Yetki | Yan etki / kural |
|---|---|---|---|---|
| auth | POST | `/api/auth/register` | public | users + wallets transaction |
| auth | POST | `/api/auth/login` | public | Spring Security session |
| auth | POST | `/api/auth/logout` | signed-in | session invalidate + CSRF |
| auth | GET | `/api/auth/me` | signed-in | user summary + roles |
| catalog | GET | `/api/games` | public/signed-in kararlaştırılacak | pagination/filter |
| catalog | GET | `/api/games/{gameId}` | public/signed-in kararlaştırılacak | detail |
| library | POST | `/api/games/{gameId}/purchase` | player | atomic wallet/ledger/license |
| library | GET | `/api/library` | player | owned games, playtime |
| sessions | POST | `/api/games/{gameId}/sessions` | player | open session rule |
| sessions | POST | `/api/sessions/{sessionId}/stop` | owner | stop and duration |
| inventory | GET | `/api/inventory` | player | own item copies |
| market | GET | `/api/market/listings` | signed-in/public kararlaştırılacak | active listing pagination |
| market | POST | `/api/market/listings` | item owner | create listing + lock rate |
| market | POST | `/api/market/listings/{listingId}/purchase` | player except seller | atomic trade |
| market | POST | `/api/market/listings/{listingId}/cancel` | seller | cancel active listing |
| wallet | GET | `/api/wallet` | owner | current balance |
| wallet | GET | `/api/wallet/entries` | owner | paged ledger |
| publisher | GET/POST/PATCH | `/api/publishers/...` | publisher owner | scoped games/stats |
| admin | GET/PATCH | `/api/admin/users/...` | admin | account enabled flag |
| admin | POST | `/api/admin/topups` | admin | demo topup + ledger |
| admin | GET/PATCH | `/api/admin/commissions/...` | admin | 2 independent rates |

Not all route variants have been designed, e.g. genre CRUD, publisher onboarding, session recovery, error paths; add them only if feature needs them and get contract approval if shared/important.

## 3. Öneri DTO örnekleri — DRAFT, ürün verisi değil

```json
{
  "gameId": 42,
  "title": "Sample Game",
  "price": "100.00",
  "publisherName": "Example Publisher",
  "status": "ACTIVE"
}
```

```json
{
  "code": "INSUFFICIENT_FUNDS",
  "message": "Not enough demo balance",
  "details": null
}
```

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalItems": 0
}
```

Son sözleşmede id numara aralığı, alanların nullability'si, hata kodları, timezone, CSRF token alma yöntemi, input validation ve JSON decimal türü tek tek tanımlansın. Backend ve frontend ortak contract testleri kullanmalı.

## 4. Servis sözleşmeleri (davranış, henüz Java imzaları değil)

| Sözleşme | Sorumlu modül | Girdi/çıktı davranışı | Doğrulama |
|---|---|---|---|
| CurrentActor | identity | authenticated principal → userId / isAdmin / active status | login_enabled false ise reddet |
| PublisherOwnership | identity/publisher | actor, publisher → sahiplik boolean veya hata | owner_user_id eşleşmesi |
| WalletPosting | wallet | owner wallets, signed deltas, source reference → atomic balance & entries | lock, sufficient balance, entry checks |
| CommissionSnapshot | wallet | action and effective setting → rate, amount, payout | purchase vs listing anı; rounding open |
| GamePurchase | library | actor, game → purchase/license and ledger | UNIQUE user-game, balance, publisher, lock |
| MarketTrade | market | actor, listing → SOLD, ownership, ledger | active listing, not seller, ownership, one sale |
| PlaySession | library | actor, owned game → start/stop | open-session policy open; bounded recovery |
| SeedInventory | data pipeline | user+item_type → owned unique item copies | valid FKs; never invent actual loot |

**Kritik:** `WalletPosting` ayrı bir transaction açıp `REQUIRES_NEW` ile commit etmez; çağıran işlemin transaction sınırında çalışır. Başka feature'lar `wallets.balance` veya `wallet_entries`'yi keyfi SQL ile değiştiremez.

## 5. Sözleşme dondurma prosedürü (`TASK-003`)

1. İş paketlerini karşılaştır, her endpoint ve request/response için minimum gerekli alanları seç.
2. Para temsil/rounding, session/CSRF, zaman dilimi ve açık oturum politikasındaki belirsizlikleri kullanıcıya kısa gerekçeyle sun.
3. Kullanıcı onayından sonra bu belgenin üst bilgisi `APPROVED v1` yapılır; hata kodları ve API tablosu somutlaştırılır.
4. Frontend/backend görevlendirmeleri ve testleri bu sürümü referans alır. Önemli sözleşme değişikliği: önce etki analizi ve onay.
