<div class="cover">
<div class="uni">TOBB EKONOMİ VE TEKNOLOJİ ÜNİVERSİTESİ</div>
<div class="course">Bilgisayar Mühendisliği Bölümü · BİL372 Veritabanı Sistemleri</div>
<div class="name">GAMEHUB</div>
<div class="sub">Dijital Oyun Mağazası ve Topluluk Pazaryeri</div>
<div class="kind">Proje Son Raporu</div>
<div class="meta">
Grup üyeleri<br>
Yunus Emre Biçer — 241101009<br>
Murat Can Işık — 241101013<br><br>
Teslim tarihi: 3 Aralık 2026<br><br>
Kaynak kod (GitHub)<br>
<a href="https://github.com/YunusEmre113/gamehub-bil372">github.com/YunusEmre113/gamehub-bil372</a>
</div>
</div>

<<pagebreak>>

## İçindekiler

<<toc>>

<<pagebreak>>

## 1. Gerçek Dünya Probleminin Tanımı

Dijital oyun platformları üç işi birlikte yapar: oyun satar, kullanıcının satın aldığı oyunları bir **kütüphanede** tutar ve oyun içi sanal eşyaların oyuncular arasında alınıp satıldığı bir **pazaryeri** işletir. Bu işlerin ortak noktası veritabanı tarafındadır: aynı anda birçok kullanıcı para harcar, bir eşya el değiştirir, satış geliri birden fazla tarafa bölünür ve bütün bu hareketlerin geçmişi sonradan denetlenebilir olmalıdır.

**GameHub**, Steam'den esinlenen, B2C odaklı kurgusal bir platformdur. Oyuncular oyunları inceler, sanal cüzdanla satın alır, kütüphanelerinde görür, Oyna/Durdur işleviyle (gerçek oyun çalıştırmadan) oynama oturumu kaydeder ve sahip oldukları tekil eşyaları sabit fiyatla satar. Oyunları yayıncı şirketler sunar; satış geliri yöneticinin kişisel cüzdanına değil **şirket cüzdanına**, platform komisyonu ise girişe kapalı bir **SYSTEM** hesabına aktarılır.

Projenin odağı oyun çalıştırmak değil; oyun satışlarını, kütüphaneleri, sanal eşya mülkiyetini ve finansal hareketleri ilişkisel bir veritabanında **tutarlı** biçimde yönetmektir.

**Mevcut sistem.** Ekibin devraldığı bir sistem yoktur; proje sıfırdan tasarlanmıştır. Örnek alınan kavramlar (mağaza, kütüphane, topluluk pazarı, yayıncı geliri) bu tür platformlarda yaygın olan kavramlardır.

## 2. Gereksinim Analizi

### 2.1 İhtiyacın belirlenmesi

Sistemin çözmesi gereken problemler şunlardır:

- Bir oyunun aynı kullanıcıya iki kez satılmaması.
- Bir eşyanın aynı anda iki ilanda bulunmaması ve bir ilanın iki kişiye satılmaması.
- Bakiyenin eksiye düşmemesi; hata durumunda paranın "yarım" aktarılmaması.
- Komisyon oranı sonradan değişse bile geçmiş satışların aynı kalması.
- Her para hareketinin izlenebilmesi ve bakiyenin hareketlerle her an doğrulanabilmesi.
- Büyük hacimde veri üzerinde analiz sorgularının çalışabilmesi.

### 2.2 Kullanıcı rolleri

| Rol | Yapabildikleri |
|---|---|
| Ziyaretçi | Kataloğu ve oyun detayını görür; kayıt olur, giriş yapar. |
| Oyuncu | Oyun satın alır; kütüphane, oturum, envanter, pazar ve cüzdan işlemlerini yapar. |
| Yayıncı sorumlusu | Sahip olduğu şirketin oyunlarını ekler/günceller; satış ve net gelir istatistiklerini görür. |
| Yönetici (admin) | Hesapları açar/kapatır, demo bakiye yükler, iki komisyon oranını değiştirir. |
| Platform hesabı (SYSTEM) | Komisyonların toplandığı teknik hesap; giriş yapamaz. |

### 2.3 Fonksiyonel gereksinimler

1. Kayıt, giriş, çıkış; oturum bilgisinin sunucuda tutulması.
2. Oyun listeleme, ada ve türe göre filtreleme, oyun detayı.
3. Sanal cüzdanla oyun satın alma; kütüphanede görüntüleme.
4. Oyun oturumunu başlatma/durdurma ve toplam oynama süresi.
5. Envanteri görme; eşyayı sabit fiyatla listeleme, ilanı iptal etme, başka bir kullanıcının ilanını satın alma.
6. Cüzdan bakiyesi ve hareket geçmişi.
7. Yayıncı paneli: oyun ekleme/güncelleme, satışa açma/kaldırma, satış istatistiği.
8. Admin paneli: kullanıcı arama, hesap açma/kapatma, demo bakiye yükleme, komisyon oranları.
9. Analitik sorgular, görünümler (view) ve veritabanı düzeyinde rol yetkileri.

### 2.4 İş kuralları ve nerede korundukları

| No | Kural | Koruyan mekanizma |
|---|---|---|
| K1 | Bir kullanıcı aynı oyunu bir kez alabilir. | `UNIQUE(user_id, game_id)` + servis kontrolü |
| K2 | Bir kullanıcının aynı anda en fazla bir açık oyun oturumu olur. | Servis: kullanıcı satırı `FOR UPDATE`; ayrıca satın alma başına `UNIQUE(open_purchase_id)` |
| K3 | Açık unutulan oturum en fazla 8 saat sayılır. | Servis (sonraki başlatmada ya da durdurmada kapatılır) |
| K4 | Bir eşyanın aynı anda en fazla bir aktif ilanı olur. | `UNIQUE(active_item_id)` (hesaplanan sütun) |
| K5 | Bir ilan en fazla bir satışa dönüşür. | `UNIQUE(listing_id)` + satır kilidi |
| K6 | Yalnız sahibi eşyasını listeleyebilir; kimse kendi ilanını satın alamaz. | Servis (kilit sonrası tekrar kontrol) |
| K7 | Bakiye negatif olamaz. | `CHECK(balance >= 0)` + servis |
| K8 | Komisyon + net pay = ödenen tutar. | `CHECK` + `BigDecimal` hesap |
| K9 | Oyun komisyonu satın alma anında, pazar komisyonu ilan açılırken sabitlenir. | Satış/ilan satırında oran saklanır |
| K10 | Her cüzdanın sahibi ya bir kullanıcı ya bir yayıncıdır. | `CHECK` (XOR) + ayrı `UNIQUE` |
| K11 | Oyun ve pazar satışında üç cüzdan hareketi yazılır, toplamları 0'dır. | Servis (tek transaction) |
| K12 | Demo bakiye yalnız admin tarafından ve pozitif tutarla yüklenir. | Servis yetki kontrolü + `CHECK` |
| K13 | SYSTEM hesabı giriş yapamaz, devre dışı hesapların oturumu geçersizdir. | Güvenlik katmanı |

### 2.5 Fonksiyonel olmayan gereksinimler

- **Tutarlılık:** finansal işlemler tek veritabanı transaction'ında (ACID), satır kilitleriyle.
- **Güvenlik:** parola BCrypt ile saklanır; sunucu oturumu, CSRF koruması, sunucu tarafında yetki denetimi.
- **Veri hacmi:** ana işlem tablolarında en az 250.000 sentetik satır, toplu (batch) yükleme.
- **İzlenebilirlik:** para hareketleri silinmez ve değiştirilmez.

### 2.6 Kapsam dışı

Gerçek oyun çalıştırma/indirme, gerçek ödeme veya para çekme, açık artırma, kullanıcılar arası doğrudan takas, arkadaş/sohbet sistemi, Workshop ve rastgele eşya düşürme (loot). Oyuncuların ilk eşyaları demo verisiyle gelir.

### 2.7 Ara rapordaki plana göre farklar

| Ara rapordaki plan | Son uygulama | Neden |
|---|---|---|
| Admin panelinde "kullanıcı/oyun yönetimi" | Admin kullanıcı, demo bakiye ve komisyon yönetir; oyun yönetimi yayıncı panelindedir. | Oyun, sahibi olan yayıncının sorumluluğunda tutuldu. |
| Oyna/Durdur ekranında sayaç | Canlı sayaç yoktur; süre sunucuda hesaplanır ve durdurunca gösterilir. | Süre için istemci saatine güvenilmez; canlı gösterim eklenmedi. |
| Açık oturum "sonraki girişte" kapatılır | Sonraki oturum başlatmada veya durdurmada kapatılır. | Kurtarma, oturumu etkileyen işleme bağlandı. |
| Yayıncı hesabının cüzdanla birlikte oluşturulması | Yayıncı oluşturma ekranı yoktur; yayıncılar ve cüzdanları demo verisiyle gelir. | Zorunlu akışlar arasında değildi. |

Planlanan menülerin geri kalanı (giriş/kayıt, mağaza, detay, kütüphane, envanter, pazaryeri, cüzdan, yayıncı ve admin panelleri) uygulanmıştır.

## 3. Kavramsal Tasarım (EER)

### 3.1 Varlıklar ve öznitelikler

| Varlık | Anahtar öznitelik(ler) | Diğer öznitelikler |
|---|---|---|
| KULLANICI | user_id; username; email | password_hash, login_enabled, is_admin, created_at |
| YAYINCI | publisher_id | name, status, created_at |
| OYUN | game_id | title, description, price, cover_url, status, created_at |
| TÜR | genre_id; name | — |
| SATIN ALMA (lisans) | purchase_id; (kullanıcı, oyun) | price_paid, commission_rate, purchased_at; türetilmiş: commission_amount, publisher_payout |
| OYUN OTURUMU | session_id | started_at, ended_at; türetilmiş: süre |
| EŞYA TÜRÜ | item_type_id; (oyun, name) | rarity |
| EŞYA KOPYASI | inventory_item_id | acquired_at |
| PAZAR İLANI | listing_id | price, status, commission_rate_locked, created_at, closed_at |
| PAZAR SATIŞI | trade_id; (ilan) | price_paid, commission_rate, traded_at; türetilmiş: commission_amount, seller_payout |
| CÜZDAN | wallet_id | balance |
| CÜZDAN HAREKETİ | entry_id | entry_type, amount_delta, created_at |
| PLATFORM AYARI | setting_key | setting_value, updated_at |

### 3.2 İlişkiler ve yapısal kısıtlar

| İlişki | Taraflar | Çokluk | Katılım |
|---|---|---|---|
| SAHİPTİR | KULLANICI – YAYINCI | 1:N | Yayıncı tam, kullanıcı kısmi |
| YAYIMLAR | YAYINCI – OYUN | 1:N | Oyun tam |
| TÜRÜ | OYUN – TÜR | M:N | İki taraf kısmi |
| YAPAR / KONUSU | KULLANICI, OYUN – SATIN ALMA | 1:N | Satın alma tam |
| OYNANIR | SATIN ALMA – OTURUM | 1:N | Oturum tam |
| TANIMLAR | OYUN – EŞYA TÜRÜ | 1:N | Eşya türü tam |
| KOPYASI | EŞYA TÜRÜ – EŞYA KOPYASI | 1:N | Kopya tam |
| ELİNDE TUTAR | KULLANICI – EŞYA KOPYASI | 1:N | Kopya tam (her kopyanın bir güncel sahibi var) |
| İLAN EDİLİR | EŞYA KOPYASI – İLAN | 1:N | İlan tam |
| SATICI | KULLANICI – İLAN | 1:N | İlan tam |
| SATILIR | İLAN – SATIŞ | 1:1 | Satış tam, ilan kısmi |
| ALICI | KULLANICI – SATIŞ | 1:N | Satış tam |
| CÜZDANI | CÜZDAN SAHİBİ – CÜZDAN | 1:1 | Cüzdan tam |
| HAREKETİ | CÜZDAN – HAREKET | 1:N | Hareket tam |
| KAYNAK / YÜKLEYEN | SATIN ALMA, SATIŞ, admin KULLANICI – alt sınıf hareketleri | 1:N | Alt sınıf tam |

### 3.3 EER'e özgü yapılar

- **Kategori (birleşim tipi):** `CÜZDAN SAHİBİ`, `KULLANICI` ve `YAYINCI` varlık tiplerinin birleşimidir. Bir cüzdanın sahibi bu ikisinden tam olarak biridir. SYSTEM ayrı bir varlık değil, kullanıcı varlığının özel bir kaydıdır.
- **Özelleştirme:** `CÜZDAN HAREKETİ` üç alt sınıfa ayrılır: oyun alımı hareketi, pazar hareketi ve demo yükleme. Özelleştirme **ayrık** (bir hareket tek türdedir) ve **tamdır** (her hareket bir türe aittir). Ayırıcı öznitelik `entry_type`'tır.
- **Türetilmiş öznitelikler:** oturum süresi `started_at` ve `ended_at`'ten hesaplanır. Komisyon tutarı ve net pay fiyat ile orandan türetilir (saklanma gerekçesi Bölüm 4.3'te).
- **Tarihsel roller:** ilandaki `SATICI`, kopyanın güncel sahibinden (`ELİNDE TUTAR`) ayrı bir ilişkidir; satıştan sonra güncel sahip alıcı olur, ilandaki satıcı değişmez.

### 3.4 EER diyagramları

Model okunabilirlik için üç diyagrama bölünmüştür (Şekil 1–3, sonraki üç sayfa): katalog–lisans–oturum, envanter–pazaryeri ve cüzdan.

![Şekil 1. EER — katalog, lisans ve oyun oturumu](diagrams/eer-1-katalog.svg|diagram)

![Şekil 2. EER — envanter ve pazaryeri](diagrams/eer-2-pazar.svg|diagram)

![Şekil 3. EER — cüzdan, kategori ve özelleştirme](diagrams/eer-3-cuzdan.svg|diagram)

## 4. Mantıksal Tasarım

### 4.1 EER modelden ilişkisel modele geçiş

| Adım | Uygulanan dönüşüm |
|---|---|
| Güçlü varlıklar | Her biri bir ilişki (tablo); yapay `BIGINT` birincil anahtar, doğal anahtarlar `UNIQUE`. |
| 1:N ilişkiler | N tarafına yabancı anahtar (`games.publisher_id`, `game_sessions.purchase_id` vb.). Tam katılım `NOT NULL` ile. |
| M:N ilişki (oyun–tür) | `game_genres(game_id, genre_id)` ilişki tablosu; bileşik birincil anahtar. |
| Niteliği olan M:N (kullanıcı–oyun alımı) | `game_purchases` ayrı ilişki; oturumlar ve para hareketleri buna bağlanır. |
| 1:1 ilişki (ilan–satış) | Tam katılan tarafa yabancı anahtar: `market_trades.listing_id` `NOT NULL UNIQUE`. |
| Kategori (cüzdan sahibi) | `wallets` içinde boş olabilen `user_id` ve `publisher_id`; tam birinin dolu olmasını sağlayan `CHECK` ve ayrı `UNIQUE`. |
| Özelleştirme (hareket türü) | Tek tablo (`wallet_entries`), tür sütunu `entry_type`, alt sınıfa özgü boş olabilen yabancı anahtarlar ve bunları türe göre zorlayan `CHECK`. |
| Türetilmiş öznitelikler | Oturum süresi saklanmaz. Satış anındaki komisyon tutarı ve pay saklanır (tarihsel kayıt). |

### 4.2 İlişkisel şema

Birincil anahtarlar kalın, yabancı anahtarlar `→` ile gösterilmiştir.

- users(**user_id**, username, email, password_hash, login_enabled, is_admin, created_at)
- publishers(**publisher_id**, owner_user_id → users, name, status, created_at)
- games(**game_id**, publisher_id → publishers, title, description, price, cover_url, status, created_at)
- genres(**genre_id**, name)
- game_genres(**game_id** → games, **genre_id** → genres)
- game_purchases(**purchase_id**, user_id → users, game_id → games, price_paid, commission_rate, commission_amount, publisher_payout, purchased_at)
- game_sessions(**session_id**, purchase_id → game_purchases, started_at, ended_at, open_purchase_id)
- item_types(**item_type_id**, game_id → games, name, rarity)
- inventory_items(**inventory_item_id**, item_type_id → item_types, owner_user_id → users, acquired_at)
- market_listings(**listing_id**, inventory_item_id → inventory_items, seller_id → users, price, status, commission_rate_locked, created_at, closed_at, active_item_id)
- market_trades(**trade_id**, listing_id → market_listings, buyer_id → users, price_paid, commission_rate, commission_amount, seller_payout, traded_at)
- wallets(**wallet_id**, user_id → users, publisher_id → publishers, balance)
- wallet_entries(**entry_id**, wallet_id → wallets, entry_type, amount_delta, market_trade_id → market_trades, game_purchase_id → game_purchases, actor_user_id → users, created_at)
- platform_settings(**setting_key**, setting_value, updated_at)

Şemanın bütünü Şekil 4'te (sonraki sayfa) gösterilmiştir.

![Şekil 4. İlişkisel şema diyagramı (14 tablo, 20 yabancı anahtar)](diagrams/iliskisel-sema.svg|diagram)

### 4.3 Normalizasyon

**1NF:** bütün sütunlar tek değerlidir; tekrarlayan grup yoktur (bir oyunun türleri virgüllü metin olarak değil `game_genres` satırlarıyla tutulur). **2NF:** bileşik aday anahtarı olan tablolarda (`game_genres`; `game_purchases` için `(user_id, game_id)`; `item_types` için `(game_id, name)`) anahtarın yalnız bir parçasına bağlı sütun yoktur.

| Tablo | Aday anahtar(lar) | Anahtar dışı belirleyici | Ulaşılan düzey |
|---|---|---|---|
| users | {user_id}, {username}, {email} | yok | BCNF |
| publishers | {publisher_id} | yok | BCNF |
| games | {game_id} | yok | BCNF |
| genres | {genre_id}, {name} | yok | BCNF |
| game_genres | {game_id, genre_id} | yok | BCNF |
| game_purchases | {purchase_id}, {user_id, game_id} | {price_paid, commission_amount} → publisher_payout | 2NF |
| game_sessions | {session_id} | yok (open_purchase_id sanal sütundur) | BCNF |
| item_types | {item_type_id}, {game_id, name} | yok | BCNF |
| inventory_items | {inventory_item_id} | yok | BCNF |
| market_listings | {listing_id} | yok (active_item_id sanal sütundur) | BCNF |
| market_trades | {trade_id}, {listing_id} | {price_paid, commission_amount} → seller_payout | 2NF |
| wallets | {wallet_id} (user_id ve publisher_id boş olabilen UNIQUE) | yok | BCNF |
| wallet_entries | {entry_id} | {market_trade_id, game_purchase_id} → entry_type | 2NF |
| platform_settings | {setting_key} | yok | BCNF |

**3NF/BCNF'e uymayan üç tablo ve gerekçeleri**

1. **game_purchases ve market_trades:** `CHECK(commission_amount + publisher_payout = price_paid)` nedeniyle fiyat ve komisyon tutarı, anahtar olmadıkları hâlde net payı belirler; bu 3NF'i ihlal eder. 3NF/BCNF'e geçmek için net pay (ve fiyat ile orandan hesaplanan komisyon tutarı) kaldırılıp her okumada hesaplanabilirdi. Bilinçli olarak saklanmaktadır: satır bir **makbuzdur**; ödenen tutar, o günkü oran ve paylaşım sonradan değişen fiyat, oran veya yuvarlama kuralından etkilenmemelidir. Tutarsızlık riski `CHECK` ile kapatılır, yuvarlama (`HALF_UP`) testlerle doğrulanır.
2. **wallet_entries:** kaynak türü `CHECK`'i gereği hangi yabancı anahtarın dolu olduğu `entry_type`'ı belirler. `entry_type`, EER'deki özelleştirmenin ayırıcı özniteliğidir; sorgularda türe göre süzmeyi kolaylaştırdığı için açıkça saklanır ve `CHECK` iki bilginin çelişmesini engeller.

Ayrıca tablolar arası bilinçli tekrarlar vardır: `market_trades.price_paid` ve `commission_rate`, bağlı ilandaki değerlerin satış anındaki kopyasıdır; `wallets.balance`, `wallet_entries` toplamının saklanan hâlidir. Bu ikincisi tek tablolu bir fonksiyonel bağımlılık değil, çok tablolu bir muhasebe değişmezidir; servis transaction'ı ile korunur ve denetim sorgularıyla doğrulanır (Bölüm 5.7).

**Ayrıştırma örnekleri.** Oyun–tür ilişkisi `game_genres`'e ayrılmasaydı tür adları oyun satırlarında tekrar ederdi. Eşya türü (`item_types`) ile tekil kopya (`inventory_items`) ayrılmasaydı ad ve nadirlik her kopyada tekrarlanır, güncelleme anomalisi doğardı. Satıcı (`market_listings.seller_id`) ile güncel sahip (`inventory_items.owner_user_id`) ayrı tutulduğu için satış geçmişi bozulmaz.

## 5. Tasarımın Uyarlanması

### 5.1 Yazılım, donanım ve VTYS ortamı

| Bileşen | Değer |
|---|---|
| Donanım (ölçümlerin alındığı makine) | Intel Core i5-13500H (12 çekirdek / 16 iş parçacığı), 15,7 GB RAM, 954 GB SSD |
| İşletim sistemi | Windows 11 Home (10.0.26300) |
| VTYS | **MySQL 8.0.46**, InnoDB; yalıtım düzeyi REPEATABLE-READ, buffer pool 128 MB |
| Sunucu | Java 21 (Temurin 21.0.13), Spring Boot 3.5.7, Spring Security, **JDBC** (`JdbcTemplate`), Maven 3.9.9 |
| İstemci | React 19.2, Vite 7.2 |
| Veri üretimi | Python 3.12 (yalnız standart kütüphane) |
| Test | JUnit 5, Spring Boot Test, MockMvc; Vitest 4 ve React Testing Library |

MySQL, ilişkisel bütünlük kısıtları (`CHECK`, yabancı anahtar), hesaplanan sütun, satır kilidi, pencere fonksiyonları ve rol tabanlı yetki desteği nedeniyle seçilmiştir. JPA/Hibernate kullanılmamış, bütün SQL açıkça yazılmıştır.

### 5.2 Üç katmanlı mimari

```
Sunum katmanı     React + Vite (tarayıcı)
                      |  HTTP/JSON (/api), oturum çerezi, CSRF başlığı
Uygulama katmanı  Spring Boot: Controller → Service (@Transactional) → Repository
                      |  JDBC (MySQL Connector/J, HikariCP havuzu)
Veri katmanı      MySQL 8.0 / InnoDB (14 tablo, 3 view)
```

Tarayıcı veritabanına doğrudan bağlanmaz. Sunucu kodu özellik bazlı paketlere ayrılmıştır:

| Paket | Sorumluluk | Başlıca tablolar |
|---|---|---|
| identity | Kayıt, giriş, oturum, yetki | users, publishers, wallets |
| catalog | Oyun ve tür okuma | games, genres, game_genres |
| purchase | Oyun satın alma | game_purchases |
| library | Kütüphane ve oturum | game_purchases, game_sessions |
| market | Envanter, ilan, satış | item_types, inventory_items, market_listings, market_trades |
| wallet | Bakiye ve ledger yazımı (tek yazma noktası), komisyon | wallets, wallet_entries, platform_settings |
| publisher, admin | Panel işlevleri | games, users, platform_settings |

### 5.3 Tabloların oluşturulması ve kısıtlar

14 tablonun tamamı `database/schema.sql` ile oluşturulur (Ek A). Kısıt türleri:

| Kısıt türü | Örnekler |
|---|---|
| Birincil anahtar | Her tabloda; `game_genres`'te bileşik |
| Tekil (UNIQUE) | `username`, `email`, tür adı, `(user_id, game_id)`, `(game_id, name)`, `market_trades.listing_id`, cüzdan sahibi |
| CHECK | Negatif olmayan fiyat/bakiye, oran 0–100, `komisyon + pay = tutar`, durum listeleri, cüzdan XOR, hareket türü–kaynak uyumu, oturum bitişi ≥ başlangıcı |
| Hesaplanan sütun + UNIQUE | `active_item_id` (tek aktif ilan), `open_purchase_id` (lisans başına tek açık oturum) |
| Yabancı anahtar | 20 adet; hepsi `ON UPDATE RESTRICT` |

**Silme kuralları.** Finansal ve tarihsel veriler silinmesin diye yabancı anahtarlar `ON DELETE RESTRICT`'tir; kullanıcı, yayıncı ve oyunlar silinmek yerine pasifleştirilir (`login_enabled`, `status`). Tek istisna `game_genres.genre_id` için `ON DELETE CASCADE`'dir: bir tür silinirse yalnız oyun–tür bağı silinir, oyun etkilenmez.

"Koşullu tekillik" MySQL'de kısmi indeks olmadığı için hesaplanan sütunla kurulmuştur:

<<include:database/schema.sql|sql|CREATE TABLE market_listings (|CREATE TABLE market_trades (>>

### 5.4 Transaction yönetimi

Birbirine bağlı tabloları güncelleyen her işlem tek `@Transactional` sınırındadır; hata olursa tamamı `ROLLBACK` edilir.

| İşlem | Aynı transaction'da yazılanlar | Kilit sırası |
|---|---|---|
| Kayıt | users + wallets | — |
| Oyun satın alma | game_purchases + 3 wallet_entries + 3 wallets | oyun satırı → cüzdanlar (artan wallet_id) |
| Pazar satışı | market_trades + 3 hareket + bakiyeler + ilan SOLD + eşya sahibi | eşya → ilan → cüzdanlar (artan wallet_id) |
| Demo bakiye | wallet_entries + wallets | cüzdan |
| Oturum başlat/durdur | game_sessions | kullanıcı satırı (→ oturum satırı) |

Kritik satırlar `SELECT ... FOR UPDATE` ile kilitlenir ve kurallar **kilit alındıktan sonra** yeniden kontrol edilir. Bütün akışlar kaynakları aynı sırada kilitlediği için karşılıklı bekleme (deadlock) riski azaltılmıştır. Cüzdan yazımı tek modülden (`WalletPosting`) yapılır. Oyun satın alma örneği:

<<include:backend/src/main/java/edu/bil372/gamehub/purchase/GamePurchaseService.java|java|@Transactional|    private static ApiException alreadyOwned>>

Komisyon `BigDecimal` ile hesaplanır: `komisyon = yuvarla(fiyat × oran / 100, 2, HALF_UP)`, `net pay = fiyat − komisyon`. Örnek: 19,99 × %30 → komisyon 6,00, pay 13,99. İki parça her zaman fiyata eşittir. Para için kayan nokta kullanılmaz; veritabanında `DECIMAL(12,2)`.

### 5.5 Güvenlik ve yetkilendirme

#### Uygulama düzeyi

- Sunucu tarafında oturum; çerez `HttpOnly` ve `SameSite=Lax`. Değiştiren her istek CSRF belirteci taşır.
- Parolalar BCrypt ile saklanır; API yanıtlarında parola özeti yer almaz.
- İşlemi yapan kullanıcı oturumdan belirlenir; istek gövdesindeki kimliğe güvenilmez.
- Devre dışı bırakılan hesabın açık oturumu bir sonraki istekte geçersiz kılınır; SYSTEM giriş yapamaz.
- Yayıncı uçlarında sahiplik, admin uçlarında yönetici yetkisi sunucuda denetlenir. Kullanıcı girdisi sorgulara parametre olarak bağlanır.

#### Veritabanı düzeyi: GRANT / REVOKE

Uygulama yetkilerinden bağımsız olarak iki MySQL rolü tanımlanmıştır:

- `gamehub_app_role`: yalnız DML; DDL yok. `wallet_entries` yalnız eklenebilir, `game_purchases` ve `market_trades` değiştirilemez.
- `gamehub_report_role`: yalnız üç view üzerinde `SELECT`; temel tablolara erişemez.

<<include:database/security/roles_and_grants.sql|sql>>

Roller yalıtılmış sentetik veritabanında (`gamehub_synth`) oluşturuldu ve izinli/yasak işlemler gerçekten denendi (`verify_app.sql`, `verify_report.sql`):

| Hesap | Deneme | Sonuç |
|---|---|---|
| uygulama | `SELECT users`; `UPDATE wallets` | izinli (5000 satır; başarılı) |
| uygulama | `UPDATE wallet_entries`, `DELETE wallet_entries`, `DELETE game_purchases` | `ERROR 1142` (reddedildi) |
| uygulama | `DROP TABLE`, `CREATE TABLE` | `ERROR 1142` |
| rapor | üç view'dan okuma | izinli (500 / 40000 / 0 uyumsuzluk) |
| rapor | `SELECT users`, `SELECT wallets`, view üzerinden `UPDATE`, `INSERT games` | `ERROR 1142` |

### 5.6 Görünümler (view)

Üç raporlama görünümü tanımlanmıştır. Hiçbiri e-posta veya parola özeti göstermez.

<<include:database/views/views.sql|sql>>

| View | Amaç | Sentetik veride sonuç |
|---|---|---|
| `v_game_sales_summary` | Oyun başına satış adedi, brüt gelir, komisyon, yayıncı payı | 500 satır; `SUM(purchases)` = 100.000 |
| `v_market_trade_history` | Pazar işlem geçmişi (oyun, eşya, satıcı, alıcı, tutarlar) | 40.000 satır |
| `v_wallet_reconciliation` | Saklanan bakiye ile ledger toplamının farkı | 5.100 cüzdan, **0 uyumsuzluk** |

### 5.7 Veri yükleme

**Demo verisi** (`database/seed/demo_seed.sql`) tekrar çalıştırılabilir ve yıkıcı değildir: SYSTEM, admin, 5 oyuncu, 2 yayıncı, cüzdanları, türler, 6 oyun, eşya türleri, 12 tekil eşya ve oyunculara 100,00 demo bakiye. Boş veritabanında iki kez çalıştırıldığında satır sayıları değişmemiştir (users 9, wallets 11, games 6, inventory_items 12, wallet_entries 5).

**Sentetik veri** (`database/scripts/generate_data.py`): sabit tohum (372) ile tekrarlanabilir bir ekonomi modeli üretir ve yabancı anahtar sırasıyla **çok satırlı toplu INSERT** (2.000 satırlık paketler) kullanarak yükler. Adında `synth` geçmeyen veya dolu bir veritabanına yüklemeyi reddeder.

| Tablo | Satır | Tablo | Satır |
|---|---|---|---|
| users | 5.000 | item_types | 1.500 |
| publishers | 100 | inventory_items | 60.000 |
| genres | 12 | market_listings | 54.000 |
| games | 500 | market_trades | 40.000 |
| game_genres | 977 | wallets | 5.100 |
| game_purchases | 100.000 | **wallet_entries** | **472.469** |
| **game_sessions** | **350.000** | platform_settings | 2 |

Toplam **1.089.658 satır**, 780 saniyede yüklendi. En uzun süren tablo `wallet_entries` (715 sn; bu tabloda 6 ikincil indeks ve 4 yabancı anahtar bulunur, sürenin nedeni ayrıca ölçülmedi); `game_sessions` 29 sn sürdü. `game_sessions` ve `wallet_entries` tek başlarına 250.000 satır koşulunu aşmaktadır.

**Bütünlük denetimi** (`audit_data.sql`): para eşitliği, komisyon yuvarlaması, üç bacaklı ve sıfır toplamlı ledger, bakiye = ledger toplamı, sahiplik, tek aktif ilan, oturum kuralları ve öksüz kayıtlar için **33 ihlal sayımının tamamı 0**'dır. Ayrıca bilerek kural ihlal eden **10 deneme** (UNIQUE, CHECK, yabancı anahtar) veritabanı tarafından reddedilmiştir.

### 5.8 İndeksler

Birincil anahtar ve `UNIQUE` kısıtlarının indeksleri dışında sorgu desenlerine göre aşağıdaki ikincil indeksler kullanılmaktadır (`information_schema.statistics` çıktısıyla doğrulanmıştır):

| Tablo | İndeks (sütunlar) | Kullanım amacı |
|---|---|---|
| games | idx_games_publisher (publisher_id); idx_games_status (status) | Yayıncının oyunları; aktif katalog |
| game_genres | idx_game_genres_genre (genre_id) | Türe göre filtre |
| game_purchases | idx_game_purchases_game_date (game_id, purchased_at) | Oyun satışları, dönem analizi |
| game_sessions | idx_game_sessions_purchase_start (purchase_id, started_at); idx_game_sessions_start (started_at) | Lisansın oturumları; zaman aralığı |
| inventory_items | idx_inventory_items_owner (owner_user_id); fk_inventory_items_type (item_type_id) | Envanter; türün kopyaları |
| market_listings | idx_market_listings_item; idx_market_listings_seller; idx_market_listings_status_date (status, created_at) | Eşyanın ilanları; satıcı; aktif ilan listesi |
| market_trades | idx_market_trades_buyer_date (buyer_id, traded_at) | Alıcının satın alımları |
| wallet_entries | idx_wallet_entries_wallet_date (wallet_id, created_at); _trade; _purchase; _actor | Hareket geçmişi; kaynak ve işlemi yapan |
| publishers | fk_publishers_owner (owner_user_id) | Kullanıcının yayıncıları |

`fk_` ile başlayanlar, MySQL'in yabancı anahtar için kendiliğinden oluşturduğu indekslerdir.

### 5.9 Sorgu tasarımları

Altı analitik sorgu `database/queries/Q01.sql`–`Q06.sql` dosyalarındadır. Her biri en az üç tabloyu birleştirir.

| Sorgu | Soru | Tablo sayısı | GROUP BY | HAVING | Alt sorgu | CTE | Pencere |
|---|---|---|---|---|---|---|---|
| Q01 | En yüksek net yayıncı geliri getiren oyunlar | 3 | ✓ | ✓ | | | |
| Q02 | Tür bazında sahip, aktif oyuncu oranı, oynama süresi | 5 | ✓ | | | ✓ | |
| Q03 | Eşya türüne göre pazar hacmi, fiyat, komisyon | 5 | ✓ | ✓ | ✓ | | |
| Q04 | Kayıt ayı grubunda en çok harcayan oyuncular | 3 | ✓ | ✓ | ✓ | ✓ | `RANK`, `NTILE` |
| Q05 | Yayıncıların aylık satış eğilimi | 4 | ✓ | | | ✓ | `LAG`, kümülatif ve hareketli ortalama |
| Q06 | Pazarda ortalamanın üzerinde kazanan satıcılar, kazancın oyun harcamasını karşılama oranı | 4 | ✓ | ✓ | ✓ | | |

**Çift sayım önlemi.** Bir satış `wallet_entries`'e üç satır yazar. Q04 harcamayı yalnız alıcının kendi cüzdanındaki negatif satırdan hesaplar; Q01 ve Q05 geliri ledger yerine satış tablosundan toplar. Q06 oyun harcamasını `JOIN` yerine alt sorguda hesaplar; böylece harcama, satıcının satış sayısı kadar çoğalmaz.

#### Q01 — Net yayıncı gelirine göre oyunlar

<<include:database/queries/Q01.sql|sql|SET @min_sales>>

<<result:database/queries/results/Q01.txt|5|publisher_name,title,sales,gross_revenue,platform_commission,publisher_net,avg_commission_rate>>

20 satır döner (ilk 5 gösterildi). Sentetik veride ilk dönemdeki satışlar %25, sonrakiler %30 komisyonla üretilmiştir; ortalama oranın oyundan oyuna değişmesi her satışın kendi oranını sakladığını yansıtır.

#### Q02 — Tür bazında oynama

<<include:database/queries/Q02.sql|sql|WITH owners AS>>

<<result:database/queries/results/Q02.txt|5|genre,licences,owners,active_players,active_owner_pct,sessions,play_hours>>

12 tür döner. Aktif sahip oranlarının hepsinin %97–99 aralığında olması sentetik verinin tekdüze dağılımından kaynaklanır; gerçek kullanıcı davranışı olarak yorumlanmamalıdır.

#### Q03 — Eşya türlerine göre pazar hacmi

<<include:database/queries/Q03.sql|sql|SET @min_trades>>

<<result:database/queries/results/Q03.txt|5|item_type,rarity,game,trades,volume,avg_price,price_vs_market_avg>>

20 satır döner. En yüksek hacimli türlerin bir kısmı pazar ortalamasının 1,3–1,5 katı fiyatla satılmaktadır.

#### Q04 — Kohort içinde en çok harcayanlar

<<include:database/queries/Q04.sql|sql|WITH spend AS>>

<<result:database/queries/results/Q04.txt|5|cohort,rank_in_cohort,username,total_spent,game_spent,market_spent,spend_quartile>>

Her kayıt ayı için ilk üç oyuncu döner (21 satır).

#### Q05 — Yayıncıların aylık eğilimi

<<include:database/queries/Q05.sql|sql|WITH monthly AS>>

<<result:database/queries/results/Q05.txt|5|publisher_name,sales_month,sales,net_revenue,prev_month_revenue,growth_pct,cumulative_revenue>>

1.852 satır döner. `LAG` "bir önceki satışlı ayı" karşılaştırır; satışsız ay bulunan 5 satırda büyüme iki ay öncesine göredir.

#### Q06 — Pazarda ortalamanın üzerinde kazanan satıcılar

<<include:database/queries/Q06.sql|sql|SELECT u.user_id>>

<<result:database/queries/results/Q06.txt|5|username,items_sold,market_income,game_spending,income_to_spending_pct>>

20 satır döner. `HAVING` içindeki alt sorgu satıcı başına ortalama kazancı (76,09) bir kez hesaplar; satışı olan 4.894 oyuncunun 1.994'ü bu ortalamanın üzerindedir. `SELECT` içindeki alt sorgular ilişkilidir (correlated) ve her satıcı için çalışır.

#### Sonuçların doğrulanması

Her sorgunun toplamı başka bir yoldan (çoğunlukla ledger'dan) yeniden hesaplanıp karşılaştırılmıştır (`validate_queries.sql`): **11 kontrolün 11'i tutmuştur.** Örnekler: Q01 yayıncı net geliri = yayıncı cüzdanlarına yazılan tutar (1.237.731,65); komisyon = SYSTEM cüzdanındaki oyun kredileri (523.918,35); Q04 toplam harcama = oyun ve pazar ödemeleri toplamı (2.289.973,56); Q06 satıcı kazançları = kullanıcı cüzdanlarına yazılan pazar kredileri (372.391,54).

### 5.10 Sorgu maliyeti analizi ve indeks karşılaştırması

**Yöntem.** Aynı veri (`gamehub_synth`) ve parametrelerle her sorgu iki erişim yoluyla `EXPLAIN ANALYZE` edildi: (A) optimizer'ın kendi planı, mevcut indeksler açık; (B) aynı SQL'e yalnız `IGNORE INDEX` ipucu eklenmiş. İndeks eklenmedi veya silinmedi. Her varyant 6 kez çalıştırıldı; ilki ısınma sayıldı, kalan 5 ölçümün medyanı alındı. Tek istisna Q06'nın B varyantıdır: çok uzun sürdüğü için bir kez ve 100 saniye sınırıyla çalıştırıldı.

| Sorgu | Yok sayılan indeks (B) | A: medyan (ms) | B: medyan (ms) | Sonuç |
|---|---|---|---|---|
| Q01 | idx_game_purchases_game_date | 1221 | 2229 | indeks ~1,8 kat hızlı |
| Q02 | idx_game_purchases_game_date (yalnız ilk CTE) | 10527 | 11539 | indeks ~%10 hızlı |
| Q03 | idx_market_listings_item, uq_market_trades_listing | 2387 | 1721 | **indeksli plan daha yavaş** |
| Q04 | idx_wallet_entries_wallet_date | 4785 | 4727 | fark yok (plan değişmedi) |
| Q05 | idx_game_purchases_game_date | 1163 | 2161 | indeks ~1,9 kat hızlı |
| Q06 | uq_game_purchases_user_game | 3207 | > 100.000 (tamamlanmadı) | **indeks en az 31 kat hızlı** |

**Q01: indeksli plan.** Optimizer 500 oyundan başlar ve her oyun için satışları indeksle bulur:

<<plan:Q01 / default|10>>

**Q01: indeks yok sayıldığında.** `game_purchases` baştan sona taranır (100.000 satır) ve her satır için oyun ve yayıncı ayrıca aranır; en üst birleştirmenin tahmini maliyeti 30.185'ten 79.963'e çıkar:

<<plan:Q01 / ignore_gp_game_idx|10>>

**Q03: indeksli varsayılan plan.** Birleştirme 1.500 eşya türünden başlar; 60.000 kopya ve 54.000 ilan dolaşıldıktan sonra 40.000 satışa ulaşılır:

<<plan:Q03 / default|13>>

**Q03: ipuçlu plan.** Birleştirme doğrudan 40.000 satıştan başlar ve diğer tablolara birincil anahtarla gider:

<<plan:Q03 / ignore_listing_trade_idx|13>>

**Yorum.**

- **Q01 ve Q05:** `game_purchases(game_id, purchased_at)` indeksi, tabloyu tarayıp satır başına iki arama yapmaya göre yaklaşık 1,8–1,9 kat kazandırır.
- **Q03:** indeks kullanımı her zaman daha iyi plan demek değildir. Yavaşlığın kaynağı birleştirme sırasıdır: varsayılan plan, sonuçta satışı olmayan binlerce kopya ve ilanı da dolaşır. İpuçlu planın tahmini maliyeti de daha düşüktür (60.191 < 76.139), yani optimizer bu sırayı varsayılan durumda seçmemiştir. İpucu yalnız deney amaçlıdır; uygulamada kalıcı kullanılmamıştır.
- **Q02:** süreyi 350.000 oturumun taranıp 662.728 satırlık ara sonucun gruplanması belirler; denenen indeks yalnız küçük bir bölümü etkiler.
- **Q04:** sorgu `wallet_entries`'in tamamını süzdüğü için mevcut indeks varsayılan planda da kullanılmaz. Yeni bir indeks denenmemiştir.
- **Q06:** ilişkili alt sorgu her satıcı için yeniden çalışır. `UNIQUE(user_id, game_id)` indeksiyle bir çalışma yaklaşık 0,1 ms sürer ve ortalama 20 satır okur; indeks yok sayılınca her çalışma 100.000 satırlık tabloyu baştan tarar ve yaklaşık 92 ms sürer. Sorgu 100 saniyede bitmemiş, 5.000 kullanıcının yalnız 361'ine ulaşabilmiştir. Tekillik için tanımlanan kısıtın indeksi burada sorgu performansını da belirler.

Ham ölçümler `database/benchmarks/timings.csv`, planların tamamı `plans.txt` dosyasındadır. Ölçümler tek makinede, sıcak önbellekle alınmıştır; süreler `EXPLAIN ANALYZE`'ın kendi ölçüm yükünü içerir.

## 6. Uygulama Programının Tanıtımı ve Örnek Kullanımı

### 6.1 Ekranlar ve REST uçları

| Ekran | Kim | İşlevler | Başlıca uçlar |
|---|---|---|---|
| Giriş / Kayıt | herkes | Hesap oluşturma, oturum açma/kapama | `POST /api/auth/register, login, logout` |
| Katalog ve detay | herkes | Ada/türe göre arama, sayfalama, satın alma | `GET /api/games`, `/api/genres`; `POST /api/games/{id}/purchase` |
| Kütüphane | oyuncu | Oyunlar, toplam süre, Oyna/Durdur | `GET /api/library`; `POST .../sessions`, `.../stop` |
| Cüzdan | oyuncu | Bakiye, sayfalı hareketler | `GET /api/wallet`, `/api/wallet/entries` |
| Envanter ve Pazar | oyuncu | Listeleme, iptal, satın alma, oyuna göre süzme | `GET /api/inventory`; `/api/market/listings` |
| Yayıncı paneli | yayıncı | Oyun ekleme/güncelleme, istatistik | `/api/publishers/...` |
| Admin paneli | admin | Kullanıcılar, demo bakiye, komisyonlar | `/api/admin/...` |

JSON'da kimlikler metin, para değerleri iki ondalıklı metin, zamanlar UTC'dir. Hatalar `{code, message, details}` biçimindedir; örneğin yetersiz bakiye `409 INSUFFICIENT_FUNDS`, aynı oyunu ikinci kez alma `409 ALREADY_OWNED`.

### 6.2 Kurulum ve çalıştırma

1. MySQL'de boş bir veritabanı oluşturup `schema.sql`'i (veritabanı adı uyarlanarak) ve `demo_seed.sql`'i yükleyin.
2. `GAMEHUB_DB_URL`, `GAMEHUB_DB_USER`, `GAMEHUB_DB_PASSWORD` ortam değişkenlerini tanımlayın.
3. `backend` klasöründe `mvn spring-boot:run`, `frontend` klasöründe `npm ci` ve `npm run dev`.
4. Tarayıcıda `http://localhost:5173`. Yerel demo hesapları ve parolası README dosyasındadır.

### 6.3 Örnek kullanım

Ekran görüntüleri çalışan uygulamadan alınmıştır. Her görüntünün hangi veriyle alındığı belirtilmiştir: **demo verisi** (küçük seed) veya **sentetik veri** (Bölüm 5.7).

#### Giriş, kayıt ve katalog

![Şekil 5. Giriş ekranı ve herkese açık katalog (demo verisi)](../screenshots/01-giris.png|small)

![Şekil 6. Kayıt formunda alan bazlı doğrulama: kullanıcı adı, e-posta ve parola sınırları](../screenshots/09-kayit-dogrulama.png|small)

![Şekil 7. Katalogda ada göre arama ve sayfalama: 27 sonuç, 3 sayfa (sentetik veri)](../screenshots/10-katalog-arama.png|small)

![Şekil 8. Oyun detayı; giriş yapılmadığı için satın alma kapalı (sentetik veri; kapak adresleri gerçek olmadığından görsel gizlenmiştir)](../screenshots/11-oyun-detayi.png|small)

#### Satın alma, kütüphane ve oyun oturumu

Girişli oyuncu detay ekranında "Satın al" düğmesini görür. Satın alma tek transaction'da lisansı, üç ledger hareketini ve üç bakiyeyi yazar; aynı oyunu ikinci kez alma "Bu oyuna zaten sahipsiniz." mesajıyla, yetersiz bakiye "Yetersiz bakiye." mesajıyla reddedilir. Tarayıcıda yapılan uçtan uca denemede 39,99 fiyatlı oyun alındığında alıcının bakiyesi 50,00'den 10,01'e inmiş ve üç hareketin toplamı 0 çıkmıştır.

Kütüphanede "Oyna" bir oturum açar, "Durdur" kapatır ve süreyi ekler. Açık oturum varken diğer oyunların "Oyna" düğmeleri kapalıdır; sayfa yenilense de açık oturum sunucudan okunur.

![Şekil 9. Cüzdan hareketleri ve kütüphane: açık bir oturum varken diğer oyunlar başlatılamaz (sentetik veri)](../screenshots/12-kutuphane-cuzdan.png)

#### Envanter, pazaryeri ve cüzdan

Senaryo demo verisiyle oynanmıştır: `alice` bir eşyayı 10,00'a ve bir başkasını 500,00'a listeler, `bob` önce pahalı olanı almayı dener, sonra ucuz olanı alır.

![Şekil 10. alice satıştan önce: bakiye 100,00](../screenshots/02-alice-once.png|small)

![Şekil 11. İlanlar oluşturuldu: eşyalar "ilanda", komisyon %30,00 ilana kilitlenmiş](../screenshots/03-ilan-olusturuldu.png|small)

![Şekil 12. bob satın almadan önce: bakiye 100,00](../screenshots/04-bob-once.png|small)

![Şekil 13. 500,00'lık ilan: "Yetersiz bakiye." Hiçbir kayıt değişmez](../screenshots/05-yetersiz-bakiye.png|small)

![Şekil 14. 10,00'lık ilan satın alındı: eşya bob'un envanterine geçti, ilan pazardan kalktı](../screenshots/06a-satin-alma.png|small)

![Şekil 15. bob: bakiye 90,00, "Pazar işlemi −10,00"](../screenshots/06b-bob-sonra.png|small)

![Şekil 16. alice: bakiye 107,00, "Pazar işlemi +7,00"](../screenshots/07-alice-sonra.png|small)

10,00'lık satışta alıcı −10,00, satıcı +7,00, SYSTEM +3,00 (%30) olarak kaydedilir; toplam 0'dır. SYSTEM cüzdanındaki hareket ekranlarda görünmez; aynı kural entegrasyon testlerinde doğrulanmıştır.

#### Yayıncı ve admin panelleri

Yayıncı sorumlusu yalnız kendi şirketinin oyunlarını görür ve yönetir; satıştan kaldırılan oyun herkese açık katalogdan düşer ama panelde kalır. Fiyat değişikliği eski satışları etkilemez.

![Şekil 17. Yayıncı paneli: satış adedi, brüt ve net gelir, oyun yönetimi (sentetik veri)](../screenshots/13-yayinci-paneli.png|small)

Admin hesapları açıp kapatır, demo bakiye yükler ve komisyon oranlarını değiştirir. SYSTEM değiştirilemez ve bakiye alamaz; admin kendi hesabını ve son etkin admini kapatamaz.

![Şekil 18. Admin paneli (demo verisi)](../screenshots/08-admin-topup.png|small)

### 6.4 Testler ve sonuçları

Testler 28 Kasım 2026'da çalıştırılmıştır. Entegrasyon testleri yalıtılmış gerçek bir MySQL veritabanında koşar.

| Test grubu | Sonuç |
|---|---|
| Sunucu testleri (`mvn test`: birim, API ve MySQL entegrasyon) | 123 / 123 başarılı, atlanan yok |
| İstemci testleri (`npm test`) ve derleme (`npm run build`) | 31 / 31 başarılı; derleme başarılı |
| Veri üreticisi birim testleri | 7 / 7 başarılı |

Finansal ve eşzamanlılık senaryoları:

| No | Senaryo | Beklenen ve gözlenen |
|---|---|---|
| F1 | Yeterli bakiyeyle oyun alımı | 1 lisans, 3 hareket, toplam 0 |
| F2 | Yetersiz bakiye | Hata; hiçbir kayıt kalmaz |
| F3 | Aynı oyunu ikinci kez alma (eşzamanlı dahil) | Tek tahsilat, diğeri `ALREADY_OWNED` |
| F4 | Alımın ortasında yapay hata | Tam rollback |
| F5 | İki alıcı aynı ilana aynı anda | Tam bir satış; diğeri `LISTING_NOT_ACTIVE` |
| F6 | Kendi ilanını alma | Reddedilir; etki yok |
| F7 | Başkasının eşyasını listeleme/iptal | 404 / 403; etki yok |
| F8 | Pazar satışının ortasında hata | Sahiplik, ilan, bakiye ve ledger değişmez |
| F9 | Demo bakiye yetkisi | Admin yükler; normal kullanıcı 403 |
| F10 | Komisyon oranı sonradan değişir | Eski alım ve ilanlar eski oranla kalır |
| F11 | Karşılıklı çapraz satışlar (15 tur) | Deadlock yok; para korunur; ledger = bakiye |

Ayrıca 27 Kasım 2026'da gerçek sunucu ve istemciyle tarayıcıda uçtan uca bir deneme yapılmış; bu denemede bulunan iki arayüz hatası (kayıttan sonra giriş yapılamaması ve önceki kullanıcının mesajının görünmesi) düzeltilip regresyon testi eklenmiştir.

## 7. Sonuç

GameHub'ın hedeflenen akışları çalışır durumdadır: kayıt ve giriş, katalog, oyun satın alma, kütüphane ve oyun oturumu, envanter ve pazaryeri, cüzdan geçmişi, yayıncı ve admin panelleri. Veritabanı tarafında 14 tabloluk şema, kısıtlar, transaction yönetimi, görünümler, rol tabanlı yetkiler, bir milyonu aşkın sentetik kayıt, altı analitik sorgu ve indeks karşılaştırmaları tamamlanmıştır.

**Projeden çıkan başlıca dersler**

- İş kurallarının bir bölümü kısıtlarla (UNIQUE, CHECK, hesaplanan sütun) veritabanında garanti edilebilir; sahiplik ve çok tablolu para eşitliği gibi kurallar ise transaction ve satır kilidi gerektirir.
- Kilitler her akışta aynı sırada alınmalı ve kurallar kilitten sonra yeniden kontrol edilmelidir; eşzamanlılık testleri bu tasarımla geçmiştir.
- İndeks her zaman hızlandırmaz; etkisi ölçülmeli ve plan okunmalıdır.

**Sınırlamalar**

- Pasif (`INACTIVE`) yayıncının aktif oyunları katalogda görünmeye ve satılmaya devam eder; bunun için ayrı bir kural tanımlanmamıştır.
- Kütüphane, envanter ve pazar ekranları en fazla 100 kayıt gösterir; canlı oturum sayacı ve yayıncı oluşturma ekranı yoktur; katalog listesi yayıncı değişikliğinden sonra kendiliğinden yenilenmez.
- Eşzamanlılık testleri hedefli senaryolardır; yük veya uzun süreli stres testi yapılmamıştır.
- Performans ölçümleri tek makinede ve sıcak önbellekle alınmıştır; sentetik verinin dağılımı tekdüzedir.
- Veritabanı rolleri yalıtılmış sentetik veritabanında doğrulanmıştır.

**Olası geliştirmeler:** Q04 benzeri sorgular için indeks denemeleri, raporlama için özet tablolar, pasif yayıncı kuralı, liste ekranlarında sayfalama ve yük testi.

## 8. Referanslar

1. TOBB ETÜ, BİL372 Veritabanı Sistemleri — Proje Rehberi.
2. GameHub Proje Ara Raporu, 20 Ekim 2026.
3. R. Elmasri, S. B. Navathe, *Fundamentals of Database Systems*, 7. baskı, Pearson, 2016.
4. MySQL 8.0 Reference Manual — https://dev.mysql.com/doc/refman/8.0/en/
5. Spring Boot Reference Documentation — https://docs.spring.io/spring-boot/
6. Spring Framework, JDBC erişimi (JdbcTemplate) — https://docs.spring.io/spring-framework/reference/data-access/jdbc.html
7. Spring Security Reference — https://docs.spring.io/spring-security/reference/
8. React dokümantasyonu — https://react.dev/
9. Vite dokümantasyonu — https://vite.dev/

## Ek A. Veritabanı şeması (DDL)

<<include:database/schema.sql|sql>>

<<pagebreak>>

## Ek B. Elektronik teslim içeriği ve görev dağılımı

Kaynak kod ve belgeler: [https://github.com/YunusEmre113/gamehub-bil372](https://github.com/YunusEmre113/gamehub-bil372)

| Klasör / dosya | İçerik |
|---|---|
| `database/schema.sql`, `seed/`, `scripts/` | Şema, demo verisi, sentetik veri üreticisi ve denetim |
| `database/views/`, `security/`, `queries/`, `benchmarks/` | Görünümler, roller, analitik sorgular, ölçümler |
| `backend/`, `frontend/` | Uygulama kaynak kodu ve testler |
| `docs/` | Mimari, API sözleşmesi, EER ve normalizasyon, sorgu ve indeks belgeleri |
| `docs/report/final/` | Bu raporun kaynağı (`rapor.md`), diyagram üreticisi ve PDF derleme betiği |

Uygulama görevlerinde sorumluluk paylaşımı:

| Üye | Sorumlu olduğu görevler |
|---|---|
| Yunus Emre Biçer | Başlangıç denetimi, iskelet ve ortak sözleşmeler; kimlik doğrulama; katalog; oyun satın alma; kütüphane ve oturum; yayıncı/admin; EER ve normalizasyon; analitik sorgular |
| Murat Can Işık | Demo verisi; cüzdan ve ledger; envanter ve ilan; pazar satışı; görünümler ve yetkiler; sentetik veri; indeks karşılaştırması |
| Ortak | Uçtan uca entegrasyon ve testler, son rapor, teslim kontrolü |
