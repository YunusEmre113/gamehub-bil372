# GameHub kavramsal EER ve ilişkisel modele geçiş

**Kaynak ve kapsam:** Öğretim elemanının `sources/Proje_Tanımı (1).docx` içindeki kavramsal EER ve mantıksal tasarım şartı; ara rapor `sources/372ProjeGamehub (1).pdf`; uygulanan 14 tablolu `database/schema.sql`. Bu çizim mevcut tasarımı açıklar, yeni DDL önermez. Diyagram GitHub Markdown içinde dijital olarak görüntülenir; kağıt çizim veya tarama gerekmez.

## Miniworld ve kavramsal model

Oyuncu (`users`) oyun satın alır; satın alma kalıcı lisans, her oynama ayrı `game_sessions` kaydıdır. Bir kullanıcı aynı oyunu bir kez satın alabilir ve onaylı iş kuralına göre aynı anda yalnız bir açık oyun oturumu olabilir. Yayıncı bir kullanıcıya aittir, oyunlarını yayımlar. Oyun birden çok türe, tür birden çok oyuna bağlanır. Oyun birden çok eşya türü tanımlar; `inventory_items` her biri tek sahibi olan **tekil kopya**dır. Sahibi kopyayı fiyat ve komisyon snapshot'ıyla ilan edebilir; ilan en fazla bir satışa dönüşür. Satışta kopyanın güncel sahibi değişir, tarihsel satıcı ve bedel kaydı korunur.

Kullanıcı veya yayıncı tek bir cüzdanın sahibi olabilir; **bir cüzdanın sahibi ikisinden tam biri** olmalıdır (XOR). `SYSTEM`, `users` içindeki girişe kapalı teknik hesaptır ve platform komisyonu onun kullanıcı cüzdanına yazılır. Alım/satım ve demo yükleme hareketleri değişmez `wallet_entries` satırlarıdır. `platform_settings`, oyun ve pazar komisyon oranlarını anahtar/değer olarak tutar; satış kayıtlarında o andaki oran ve tutarlar ayrıca dondurulur.

```mermaid
erDiagram
    users {
        BIGINT user_id PK
        VARCHAR username UK
        VARCHAR email UK
        BOOLEAN login_enabled
        BOOLEAN is_admin
    }
    publishers {
        BIGINT publisher_id PK
        BIGINT owner_user_id FK
        VARCHAR name
        VARCHAR status
    }
    games {
        BIGINT game_id PK
        BIGINT publisher_id FK
        VARCHAR title
        DECIMAL price
        VARCHAR status
    }
    genres {
        BIGINT genre_id PK
        VARCHAR name UK
    }
    game_genres {
        BIGINT game_id PK, FK
        BIGINT genre_id PK, FK
    }
    game_purchases {
        BIGINT purchase_id PK
        BIGINT user_id FK
        BIGINT game_id FK
        DECIMAL price_paid
        DECIMAL commission_rate
        DECIMAL commission_amount
        DECIMAL publisher_payout
    }
    game_sessions {
        BIGINT session_id PK
        BIGINT purchase_id FK
        DATETIME started_at
        DATETIME ended_at
    }
    item_types {
        BIGINT item_type_id PK
        BIGINT game_id FK
        VARCHAR name
    }
    inventory_items {
        BIGINT inventory_item_id PK
        BIGINT item_type_id FK
        BIGINT owner_user_id FK
    }
    market_listings {
        BIGINT listing_id PK
        BIGINT inventory_item_id FK
        BIGINT seller_id FK
        DECIMAL price
        VARCHAR status
        DECIMAL commission_rate_locked
    }
    market_trades {
        BIGINT trade_id PK
        BIGINT listing_id FK
        BIGINT buyer_id FK
        DECIMAL price_paid
        DECIMAL commission_rate
        DECIMAL commission_amount
        DECIMAL seller_payout
    }
    wallets {
        BIGINT wallet_id PK
        BIGINT user_id FK
        BIGINT publisher_id FK
        DECIMAL balance
    }
    wallet_entries {
        BIGINT entry_id PK
        BIGINT wallet_id FK
        BIGINT game_purchase_id FK
        BIGINT market_trade_id FK
        BIGINT actor_user_id FK
        DECIMAL amount_delta
    }
    platform_settings {
        VARCHAR setting_key PK
        VARCHAR setting_value
    }

    users ||--o{ publishers : owns
    publishers ||--o{ games : publishes
    games ||--o{ game_genres : classified_as
    genres ||--o{ game_genres : classifies
    users ||--o{ game_purchases : buys
    games ||--o{ game_purchases : licensed_as
    game_purchases ||--o{ game_sessions : played_in
    games ||--o{ item_types : defines
    item_types ||--o{ inventory_items : copied_as
    users ||--o{ inventory_items : currently_owns
    inventory_items ||--o{ market_listings : listed_in
    users ||--o{ market_listings : historically_sells
    market_listings ||--o| market_trades : closes_as
    users ||--o{ market_trades : buys_item
    users o|--o| wallets : user_owner
    publishers o|--o| wallets : publisher_owner
    wallets ||--o{ wallet_entries : records
    game_purchases o|--o{ wallet_entries : purchase_source
    market_trades o|--o{ wallet_entries : trade_source
    users o|--o{ wallet_entries : topup_actor
```

**Çizim notasyonu:** `||` = tam bir, `o|` = sıfır/bir, `o{` = sıfır/çok. Çocuk tablodaki `NOT NULL` FK, çocuğun ebeveyn ilişkisine zorunlu katılımını gösterir; ebeveyn için sıfır çocuk mümkündür. Mermaid, cüzdanın iki olası sahibi arasındaki XOR'u ve türlere özgü ledger kaynak ayrımını tek bağlantıyla ifade etmez; aşağıdaki kısıtlar diyagramın ayrılmaz parçasıdır. `platform_settings` bağımsız anahtar/değer varlığıdır, FK ilişkisi yoktur.

## İlişki ve kısıt açıklamaları

| Kavramsal ilişki | Çokluk / katılım | İlişkisel karşılık ve önemli kural |
|---|---|---|
| Kullanıcı–yayıncı–oyun | Kullanıcı 0..N yayıncı; yayıncı 0..N oyun. Her yayıncı ve oyun tam bir ebeveyne bağlı. | `publishers.owner_user_id`, `games.publisher_id` zorunlu FK. Bir kullanıcı birden çok yayıncıya sahip olabilir. |
| Oyun–tür | M:N; iki tarafta 0..N. | `game_genres(game_id,genre_id)` ilişki tablosu; bileşik PK aynı eşleşmeyi tekrar ettirmez. |
| Oyuncu–oyun lisansı–oturum | Kullanıcı/oyun 0..N satın alma; satın alma tam bir kullanıcı ve oyuna ait; satın alma 0..N oturum. | `game_purchases` ilişki varlığı, `UNIQUE(user_id,game_id)`; `game_sessions.purchase_id` zorunlu FK. `open_purchase_id` UNIQUE aynı lisans için ikinci açık oturumu DB'de engeller; kullanıcı genelindeki tek açık oturum uygulama kilidiyle sağlanır (D-15). |
| Oyun–eşya türü–tekil kopya | Oyun 0..N tür; tür 0..N kopya; her kopya tam bir tür ve güncel kullanıcı sahibi. | `item_types`, `inventory_items` ayrı varlıklardır; aynı türden çok sayıda kopya olabilir. `inventory_items.owner_user_id` güncel sahibi gösterir. |
| Kopya–ilan–satış | Kopya tarih içinde 0..N ilan, her ilan 0..1 satış; satış tam bir ilana bağlı. | `market_listings.active_item_id` koşullu UNIQUE aynı kopya için aynı anda tek ACTIVE ilanı, `market_trades.listing_id` UNIQUE tek satışı korur. `seller_id` tarihsel satıcıdır; güncel kopya sahibine her zaman eşit değildir. |
| Cüzdan sahipliği | Bir cüzdanın tam bir kullanıcı **veya** tam bir yayıncı sahibi; her sahip en fazla bir cüzdan. | `wallets.user_id`/`publisher_id` nullable FK + XOR CHECK ve ayrı UNIQUE. Sahip için cüzdan bulunması seed/register transaction sorumluluğudur; FK tek başına her sahibin cüzdanı olduğunu garanti etmez. |
| Cüzdan hareketi | Cüzdan 0..N hareket; her hareket bir cüzdana ait. | `wallet_entries.wallet_id` zorunlu; kaynak türü CHECK'i `GAME_PURCHASE`, `MARKET_TRADE`, `DEMO_TOPUP` ayrımını kısmen zorlar. Alım/satımda üç hareketin ve bakiye eşitliğinin atomik korunması servis sorumluluğudur. |

`SYSTEM` özel bir kullanıcı **rolüdür**, ayrı tablo veya yeni ilişki değildir. Admin de `users.is_admin` özelliğidir; yayıncı yetkisi `publishers.owner_user_id` ile belirlenir. Bu tasarımda genelleme/özelleştirme ayrı alt tablolar gerektirmez. `platform_settings` satış anındaki değerlerin kaynağıdır; eski satışları güncel ayara bağlayan FK kurulmaz.

## Mantıksal şemaya dönüşüm

`PK` altı çizili anahtarı, `FK →` referansı, `UK` alternatif/koşullu benzersizliği gösterir. Tam sütun tipleri ve CHECK ifadeleri `database/schema.sql` içindedir.

| İlişki | Anahtarlar ve referanslar |
|---|---|
| `users` | PK `user_id`; UK `username`, `email` |
| `publishers` | PK `publisher_id`; FK `owner_user_id → users` |
| `games` | PK `game_id`; FK `publisher_id → publishers` |
| `genres` | PK `genre_id`; UK `name` |
| `game_genres` | PK `(game_id,genre_id)`; iki bileşen `games`/`genres` FK |
| `game_purchases` | PK `purchase_id`; UK `(user_id,game_id)`; iki FK `users`/`games` |
| `game_sessions` | PK `session_id`; FK `purchase_id → game_purchases`; koşullu UK `open_purchase_id` |
| `item_types` | PK `item_type_id`; UK `(game_id,name)`; FK `game_id → games` |
| `inventory_items` | PK `inventory_item_id`; FK `item_type_id → item_types`, `owner_user_id → users` |
| `market_listings` | PK `listing_id`; FK `inventory_item_id → inventory_items`, `seller_id → users`; koşullu UK `active_item_id` |
| `market_trades` | PK `trade_id`; UK `listing_id`; FK `listing_id → market_listings`, `buyer_id → users` |
| `wallets` | PK `wallet_id`; nullable UK/FK `user_id → users` ve `publisher_id → publishers`; XOR CHECK |
| `wallet_entries` | PK `entry_id`; FK `wallet_id → wallets`, nullable `market_trade_id → market_trades`, `game_purchase_id → game_purchases`, `actor_user_id → users`; koşullu iki UNIQUE |
| `platform_settings` | PK `setting_key`; FK yok |

Tüm FK'lerde `ON UPDATE RESTRICT` vardır. `game_genres.genre_id` için `ON DELETE CASCADE`, diğer FK'lerde `ON DELETE RESTRICT` kullanılır. Oyun/yayıncı/ilan durumları fiziksel silme yerine `ACTIVE/INACTIVE`, `ACTIVE/SOLD/CANCELLED` ile tarihçeyi korur. `game_sessions.open_purchase_id` ve `market_listings.active_item_id` `VIRTUAL` hesaplanan sütunlardır; yalnız açık/aktif satırda değer taşırlar. `wallet_entries` kaynağı, ilan satıcısının güncel sahiplikle eşitliği ve cüzdan bakiyesi = ledger toplamı gibi ilişkiler tek FK ile tam ifade edilemez; servis transaction'ları ve testler gerekir.

14 tablonun aday anahtar, işlevsel bağımlılık ve normal form analizi [TASK-013-normalization.md](TASK-013-normalization.md) içindedir.
