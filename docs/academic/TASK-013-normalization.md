# GameHub 14 tablo: işlevsel bağımlılıklar ve normal formlar

**Temel:** `database/schema.sql` ve onaylı iş kuralları (`docs/interfaces.md`, D-15–D-18). `K → R`, anahtar `K`'nin o tablodaki diğer tüm temel öznitelikleri belirlediğini anlatır. `UK` MySQL `UNIQUE`, `PK` birincil anahtardır. `NULL` içeren UNIQUE ve koşullu/generated sütunları klasik aday anahtar gibi saymıyoruz. Satırlar bağımsız tekil değerler içerdiği için 14 tabloda tekrarlı grup yoktur (uygulamalı SQL anlamında 1NF); nullable alanlar ve zamanla değişen iş kuralları ayrıca değerlendirilir. 2NF/3NF/BCNF sonucu **uygulanan şema ile tasarlanan iş kuralı ayrımı** gözetilerek verilir.

## Tablo bazlı analiz

| Tablo | Aday anahtar / temel işlevsel bağımlılık | 1NF → 2NF → 3NF → BCNF değerlendirmesi |
|---|---|---|
| `users` | `user_id`, `username`, `email` ayrı aday anahtarlar; her biri → diğer temel sütunlar. | Tekil alanlar; tüm belirleyiciler aday anahtar. **BCNF**. `is_admin` ayrı alt tablo gerektiren çok değerli özellik değildir. |
| `publishers` | `publisher_id → owner_user_id,name,status,created_at`. `owner_user_id` tekil değil. | Basit PK; nonkey belirleyici yok. **BCNF**. Bir kullanıcı birden çok yayıncı sahibi olabilir. |
| `games` | `game_id → publisher_id,title,description,price,cover_url,status,created_at`. | Basit PK; aynı başlık farklı yayıncıda olabilir, başlığı anahtar saymayız. **BCNF**. |
| `genres` | `genre_id` ve `name` ayrı aday anahtar; ikisi de diğerini belirler. | İki belirleyici de anahtar. **BCNF**. |
| `game_genres` | `(game_id,genre_id)` tek aday anahtar; başka temel öznitelik yok. | M:N ilişki ayrı tabloya açılmıştır; kısmi/geçişli bağımlılık yok. **BCNF**. |
| `game_purchases` | `purchase_id` ve `(user_id,game_id)` aday anahtarlar; her biri → fiyat, oran, paylar, tarih. Ayrıca CHECK: `(price_paid,commission_amount) → publisher_payout` ve iki değer toplamı `price_paid`; onaylı hesap kuralında `(price_paid,commission_rate) → commission_amount,publisher_payout`. | 1NF ve 2NF; **3NF/BCNF değil**: hesaplanan paylar anahtar olmayan değerlerden belirlenir. Buna rağmen satın alma anındaki fiyat/oran/pay snapshot'ı tarihsel makbuz ve değişen katalog/komisyon ayarlarından bağımsız doğrulama içindir. CHECK toplamı korur; yuvarlama formülü serviste doğrulanır. Ayrıştırma tarihsel snapshot'ı kaldırmamalı. |
| `game_sessions` | `session_id → purchase_id,started_at,ended_at`. `open_purchase_id = CASE WHEN ended_at IS NULL THEN purchase_id ELSE NULL END`; dolu olduğunda UNIQUE, kapalı oturumlarda NULL tekrarlanabilir. | Temel alanların tasarımı **BCNF**. Üretilen `open_purchase_id` fiziksel modele dahil edilirse `(purchase_id,ended_at)` bu türetilmiş alanı belirler; onu bağımsız normalleştirilmiş temel öznitelik saymak doğru değildir. `VIRTUAL` olduğundan ayrı depolama tutarsızlığı yaratmaz. Kullanıcı başına tek açık oturum DB UNIQUE ile değil D-15 servis kuralıyla korunur. |
| `item_types` | `item_type_id` ve `(game_id,name)` aday anahtarlar; her biri → kalan sütunlar. `name` tek başına anahtar değil. | Her belirleyici anahtar; **BCNF**. Eşya *türü* ile tekil sahipli kopya ayrıdır. |
| `inventory_items` | `inventory_item_id → item_type_id,owner_user_id,acquired_at`. | Basit PK; aynı tür ve kullanıcı için çok kopya bulunabilir. **BCNF**. `owner_user_id` değişebilir; tarihsel sahiplik `market_listings`/`market_trades` ile yorumlanır, bu tabloda geçmiş sahip tutulmaz. |
| `market_listings` | `listing_id → inventory_item_id,seller_id,price,status,commission_rate_locked,created_at,closed_at`. `active_item_id = CASE WHEN status='ACTIVE' THEN inventory_item_id ELSE NULL END`; dolu değer için UNIQUE. | Temel alanlarda basit PK ile **BCNF**. `active_item_id` fiziksel modele katılırsa `(inventory_item_id,status)` → türetilmiş alan, dolayısıyla tüm sütun kümesine mekanik olarak BCNF demeyiz. Alan `VIRTUAL` ve koşullu benzersizlik için kullanılır. `seller_id` tarihsel satıcı; güncel kopya sahibiyle aynı olmak zorunda değildir. |
| `market_trades` | `trade_id` ve `listing_id` aday anahtarlar; her biri → buyer, fiyat/oran/pay/tarih. CHECK: `(price_paid,commission_amount) → seller_payout`; onaylı formülde `(price_paid,commission_rate) → commission_amount,seller_payout`. | 1NF ve 2NF; **3NF/BCNF değil**: hesaplanan snapshot paylar nonkey değerlerle belirlenir. Alım anındaki fiyat/oran/komisyon/pay tarihsel işlem kanıtıdır; CHECK toplamı, servis yuvarlaması korur. `listing_id` UNIQUE ikinci satışı önler. |
| `wallets` | `wallet_id → user_id,publisher_id,balance`. Kullanıcı sahibi alt kümesinde `user_id`, yayıncı sahibi alt kümesinde `publisher_id` tekildir; nullable olduklarından tüm tablo için tek başlarına klasik aday anahtar değildir. | XOR CHECK iki sahip türünü ayırır; her alt türde sahip ID'si anahtardır. Temel alanlar için **BCNF koşullu alt tür yorumu ile**; nullable birleşik tabloda klasik FD analizi doğrudan uygulanamaz. `balance` ledger toplamıyla tablolar arası tutarlılık ister, tablonun içindeki transitive FD değildir. |
| `wallet_entries` | `entry_id → wallet_id,entry_type,amount_delta,market_trade_id,game_purchase_id,actor_user_id,created_at`. `(wallet_id,market_trade_id)` ve `(wallet_id,game_purchase_id)` yalnız ilgili kaynak doluyken UNIQUE; bütün tablo aday anahtarı değildir. | Taban alanlarda bilinen nonkey FD yok; **BCNF** (kaynak türüne göre koşullu kısıtlarla). Demo topup'ta kaynak FK yok, `actor_user_id` zorunlu; alım/satımda kaynak FK ve üç kayıt servisçe doğrulanır. `amount_delta` signed değer olabilir. |
| `platform_settings` | `setting_key → setting_value,updated_at`; tek aday anahtar `setting_key`. | Basit PK; **BCNF**. `setting_value` metin olarak saklanır, oran 0..100 ve biçim doğrulaması uygulamaya aittir. |

**Özet:** Her tablo uygulamalı SQL açısından 1NF ve 2NF'dedir. `game_purchases` ile `market_trades` hesaplanan tarihsel paylar nedeniyle 3NF/BCNF iddiası taşımaz; bunlar tasarımın bilinçli snapshot seçimidir. `game_sessions` ve `market_listings` türetilmiş `VIRTUAL` sütunları ayrıca açıklanır. Diğer tabloların temel alanları belirtilen anahtar/iş kuralları altında BCNF düzeyindedir; bu ifade MySQL'in bütün uygulama invariant'larını tek başına garanti ettiği anlamına gelmez.

## Ayrıştırma gerekçesi ve tarihsel snapshot'lar

1. Oyun↔tür M:N bağı `game_genres` ile ayrıldı; oyun satırında virgülle tür listesi tutulmaz.
2. Eşya türü (`item_types`) ve kopya (`inventory_items`) ayrıldı; tür tanımı tekrarlanmaz, çok sayıda bağımsız sahipli kopya mümkündür.
3. Satın alma ve satış makbuzları cari `games.price` ya da `platform_settings.setting_value` üzerinden sonradan hesaplanmaz. Fiyat/oran değişince eski makbuzlar değişmemelidir. Türetilebilir `commission_amount` ve `payout` alanlarının saklanması normal form maliyetidir; `CHECK`, `BigDecimal` ve transaction testiyle tutarlılık sağlanır.
4. `market_listings.seller_id` satış tarihindeki aktörü saklar; `inventory_items.owner_user_id` satıştan sonra alıcı olur. Bunları tek alan sanmak yanlış FD ve yanlış geçmiş raporu üretir.
5. `wallets.balance` materialize toplamdır; `wallet_entries` ile eşitlik tek tablolu FD değil, çok tablolu muhasebe invariant'ıdır. Başlangıç bakiyesi ve demo topup da denetimde hesaba katılır. SQL şeması bu eşitliği tek başına zorlamaz.

## Sınırlar / doğrulama

Bu analiz DDL ve onaylı iş kurallarının statik incelemesidir; gerçek veri dağılımından veya DB sorgu planından normal form sonucu çıkarılmadı. Şema değiştirilmedi. `game_sessions` için kullanıcı genelinde tek açık oturum, ilanda gerçek sahiplik, üç ledger hareketi ve toplam bakiye uyumu sonraki servis/test görevlerinde doğrulanmalıdır. EER ve dönüşüm açıklaması [TASK-013-eer.md](TASK-013-eer.md) içindedir.

## Düzeltme notu (2026-11-28, son rapor hazırlığı — Yunus incelemesine)

`wallet_entries` için yukarıda "bilinen nonkey FD yok; BCNF" deniyor. `ck_wallet_entries_source` CHECK'i gereği
`{market_trade_id, game_purchase_id} → entry_type` bağımlılığı her geçerli satır kümesinde sağlanır ve sol taraf süper
anahtar değildir; NULL değer sayıldığında tablo 3NF'de değildir (2NF). Son rapor (`docs/report/final/rapor.md` §4.3) bu
yorumu ve `entry_type`'ın özelleştirme ayırıcısı olarak bilinçli saklandığını yazar.

