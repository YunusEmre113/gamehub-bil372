# Mevcut SQL şeması — statik inceleme ve plan

**Kaynak:** `sources/372ProjeGamehub (1).sql` ve aynı içerikteki `database/schema.sql`. Bu inceleme **SQL çalıştırılarak doğrulanmadı**; veri bazlı testler `TASK-001` ile yapılacak.

## 1. Tablo envanteri (14)

| Alan | Tablolar | Şemada görülen temel kural |
|---|---|---|
| hesap/yayıncı | `users`, `publishers` | username/email UNIQUE; publisher owner FK |
| katalog | `games`, `genres`, `game_genres` | price>=0, ACTIVE/INACTIVE, M:N PK |
| lisans/oturum | `game_purchases`, `game_sessions` | UNIQUE(user_id,game_id), open_purchase_id generated UNIQUE |
| eşya/pazar | `item_types`, `inventory_items`, `market_listings`, `market_trades` | unique item copy, one ACTIVE listing, one trade/listing |
| finans | `wallets`, `wallet_entries` | wallet owner XOR; nonnegative balance; ledger type source checks |
| ayarlar | `platform_settings` | GAME_COMMISSION_RATE/MARKET_COMMISSION_RATE seed %30 |

**Önemli constraint örnekleri:** `wallets` sahibi tam bir `user_id` **ya da** `publisher_id`; `market_listings.active_item_id` generated + UNIQUE; `game_sessions.open_purchase_id` generated + UNIQUE; `market_trades.listing_id` UNIQUE. `CHECK`/generated column desteği çalışacak MySQL 8.x kurulumunda doğrulanmalı.

## 2. Şemadan garanti edilenler ve uygulamada garanti edilecekler

| Özellik | Şema desteği | Uygulama sorumluluğu |
|---|---|---|
| Aynı kullanıcı aynı oyunu bir kez alır | UNIQUE(user_id,game_id) | yarış durumu 409, rollback |
| Aynı satın almaya tek açık oyun oturumu | generated UNIQUE(open_purchase_id) | kullanıcı genelinde tek açık oturum D-15 ile onaylı; uygulama satır kilidiyle korur |
| Tek eşyanın aynı anda tek aktif ilanı | generated UNIQUE(active_item_id) | ilan anında satıcı gerçekten sahip mi? |
| Bir ilandan en fazla bir trade | UNIQUE(listing_id) | satış sırayla lock, status SOLD ve mülkiyet transferi |
| Cüzdanda negatif bakiye yok | CHECK(balance>=0) | yeterli bakiye, atomik bakiye/ledger senkronu |
| Finans payları toplama eşit | `commission_amount + payout = price_paid` | cent rounding, üç tarafın toplamı, ledger |
| Yönetici demo topup yetkisi | actor_user_id / type CHECK var | gerçek is_admin kontrolü server tarafı |
| Komisyon oranları ayarlı | `setting_value VARCHAR(255)` | 0..100 doğrulama, numeric parse, rate lock |
| SYSTEM komisyon hesabı | `wallets.user_id` üzerinden mümkün | login_disabled SYSTEM seed + platform wallet |

### Önemli eşzamanlılık riskleri

- Satın alma ve trade servislerinde wallet rows / ilgili listing/item rows kilitlenmeli; invariant'lar **kilit alındıktan sonra** tekrar denetlenmeli.
- `market_listings` tablosu `seller_id` ile `inventory_items.owner_user_id` eşitliğini FK/CHECK ile tek başına sağlamıyor.
- Trade sonrası history tutulmalı; `inventory_items.owner_user_id` yeni kullanıcıya geçer, geçmiş listing satıcısı eski sahibi olarak kalır.
- Aynı oyun lisansı açık kalabilir; onaylı v1'de 8 saatlik oturum sınırı vardır, gerçek kurtarma davranışı TASK-009'da test edilecek.
- `wallet_entries` kaydı mevcut olsa da **bakiye = hareketler toplamı** SQL tarafından otomatik garanti edilmez. Başlangıç bakiyesi, topup/seed ve tutarlı ledger toplamları için doğrulama gerekir.
- Mevcut DDL'de wallet `balance` yalnız kullanıcının veya publisher'ın; platform için ayrı tablo eklemeye gerek yok, ama SYSTEM kaydı seed edilmeden platform transferi çalışmaz.

### Teknik ve belgesel uyumsuzluk

Ara rapor servis kuralı: "kullanıcı başına tek açık oyun oturumu". SQL UNIQUE ise **satın alma başına** tek açık session korur. D-15, daha sıkı kullanıcı genelindeki kuralı uygulama transaction'ında kilitleyerek gerçekleştirmeyi onayladı; şema değişikliği yapılmadı.

## 3. Schema management planı

- **Mevcut** `database/schema.sql`: orijinal baseline; kaynakla sha256 eşittir.
- `database/migrations/`: yalnız gerçek **onaylı** şema değişikliği gerekirse oluşturulacak. Dosyalar `001_...sql` gibi numaralanır, çalıştırılma geçmişi/önkoşul ve risk notu tutulur.
- Baseline güncellendiğinde yeni sıfır kurulum ile migration uygulanmış DB'nin aynı şemaya ulaştığını doğrula; ikisini rastgele farklılaştırma.
- MySQL DDL'nin implicit commit etkisi vardır; `ROLLBACK` ile her `ALTER` geri alınmaz. Destructive DDL öncesi açık kullanıcı onayı ve güvenilir yedek.
- `CREATE DATABASE ... gamehub; USE gamehub;` içerdiğinden direkt test sunucusuna yükleme güvenli değildir. Test hedefini izole et ve gerçek veritabanına dokunmadan baselini hedefe uyarlayan açık yöntem kullan; schema değiştirmeden önce izin al.

## 4. TASK-001 asgari denetim komut/kanıtları

- MySQL sürümü ve hedef DB (`SELECT VERSION()`, `SELECT DATABASE()`) doğrula; test bağlantısı gerçek DB'ye yönlenmemeli.
- DB temiz kuruluma uygulanabiliyor mu, `SHOW TABLES`, `information_schema` FK/CHECK/INDEX listesi doğru mu?
- Negatif fiyat, duplicate purchase, duplicate ACTIVE listing, wallets XOR, balance<0, double trade gibi **izole** negatif testler.
- `SHOW CREATE TABLE` baseline ile uyumlu mu; örnek veriler ve demo seed formatı ayrı doğrulansın.
- Yalnız test veritabanında çalıştır; SQL/dizin mevcut değilse **NOT_RUN** olarak belirt.

## 5. Veri modeli/EER hakkında uyarı

DDL tablo listesinden EER ilişkileri oluşturulabilir ama otomatik şema diyagramı **kavramsal EER açıklaması ve BCNF gerekçesinin yerine geçmez**. İş kuralları, anahtarlar, fonksiyonel bağımlılıklar, bazı derived field/financial snapshot tercihleri ve olası denormalizasyon ayrı raporlanmalı.
