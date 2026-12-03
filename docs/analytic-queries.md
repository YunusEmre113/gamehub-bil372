# Analitik SQL sorguları

SQL dosyaları `database/queries/Q01.sql` … `Q06.sql`,
gerçek çıktılar `database/queries/results/`, çapraz doğrulama `database/queries/validate_queries.sql`.

## Ortam ve veri

- MySQL 8.0.46 (InnoDB), yerel; şema `gamehub_synth`, `database/schema.sql` ile aynı 14 tablo.
- Veri: `database/scripts/generate_data.py --init-schema --scale 1.0` (seed 372) — toplam **1.089.658** satır,
  users 5.000, publishers 100, games 500, genres 12, game_genres 977,
  game_purchases 100.000, game_sessions 350.000, item_types 1.500, inventory_items 60.000,
  market_listings 54.000, market_trades 40.000, wallets 5.100, wallet_entries 472.469. Üreticinin kendi
  bütünlük denetimi `AUDIT: PASSED`.

## Özellik matrisi

| Sorgu | Analitik soru | JOIN'lenen tablolar | GROUP BY | HAVING | Alt sorgu | CTE | Window |
|---|---|---|---|---|---|---|---|
| Q01 | Yayıncısına en çok net gelir getiren oyunlar | 3: game_purchases, games, publishers | ✓ | ✓ (`@min_sales`) | — | — | — |
| Q02 | Tür bazında sahip sayısı, aktif oyuncu oranı, oynama süresi | 5: genres, game_genres, game_purchases, game_sessions, games | ✓ | — | — | ✓ (2 CTE) | — |
| Q03 | Pazar eşya türlerine göre hacim, fiyat, komisyon, satış süresi | 5: market_trades, market_listings, inventory_items, item_types, games | ✓ | ✓ (`@min_trades`) | ✓ skaler (pazar ortalaması) | — | — |
| Q04 | Kayıt ayı grubunda en çok harcayan oyuncular ve çeyrekleri | 3: users, wallets, wallet_entries | ✓ | ✓ | ✓ skaler (ortalama harcama) | ✓ (2 CTE) | ✓ `RANK() PARTITION BY`, `NTILE(4)` |
| Q05 | Yayıncıların aylık satış eğilimi | 4: publishers, games, game_purchases, wallets | ✓ | — | — | ✓ | ✓ `LAG`, kümülatif `SUM() OVER`, `AVG() OVER (ROWS 2 PRECEDING)`, adlı `WINDOW` |
| Q06 | Pazarda ortalamanın üzerinde kazanan satıcılar | 3 + alt sorguda 1: market_trades, market_listings, users; game_purchases | ✓ | ✓ (ortalamayla) | ✓ iç içe ve ilişkili | — | — |

Her sorgu en az 3 tablo JOIN içerir; altısı birlikte GROUP BY, HAVING, alt sorgu, CTE ve window yapılarının
hepsini kapsar.

## Çift sayımı önleme

- Bir oyun alımı veya pazar işlemi `wallet_entries`'e **3 satır** yazar (alıcı −, yayıncı/satıcı +, SYSTEM +).
  Q04 harcamayı yalnız alıcının kendi cüzdanındaki tek **negatif** satırdan hesaplar; Q01/Q05 geliri ledger
  yerine doğrudan `game_purchases`'tan toplar.
- Q02'de çok türlü bir oyun her türünde bir kez sayılır (tür bazında analiz amacı); aynı tür içinde çift
  sayım yoktur (`game_genres` PK = `(game_id, genre_id)`).
- Q05'te `wallets` yayıncı başına tek satırdır (`uq_wallets_publisher`), JOIN satır çoğaltmaz.

## Doğrulama (2026-12-03)

`validate_queries.sql` her sorgunun toplamını başka bir yoldan, çoğunlukla ledger'dan, hesaplayıp karşılaştırır.
Sonuç: **11/11 OK** (`database/queries/results/validation.txt`).

| Kontrol | Beklenen | Gerçek |
|---|---|---|
| V1 Q01 yayıncı net = yayıncı cüzdanı GAME_PURCHASE kredileri | 1.237.731,65 | 1.237.731,65 |
| V2 Q01 komisyon = SYSTEM cüzdanı GAME_PURCHASE kredileri | 523.918,35 | 523.918,35 |
| V3 Q02 lisans toplamı = alım × tür (ACTIVE) | 189.262 | 189.262 |
| V4 Q02 aktif oyuncu > sahip olan tür sayısı | 0 | 0 |
| V5 Q03 tür bazında işlem toplamı = tüm işlemler | 40.000 | 40.000 |
| V6 Q03 pazar hacmi = pozitif MARKET_TRADE bacakları | 528.323,56 | 528.323,56 |
| V7 Q04 ledger harcaması = oyun + pazar ödenen tutarı | 2.289.973,56 | 2.289.973,56 |
| V8 Q04 negatif bacak sayısı = alım + işlem | 140.000 | 140.000 |
| V9 Q05 aylık gelir toplamı = toplam yayıncı payı | 1.237.731,65 | 1.237.731,65 |
| V10 Q05 bakiyesi toplam payından farklı yayıncı | 0 | 0 |
| V11 Q06 satıcı kazançları = kullanıcı cüzdanlarındaki MARKET_TRADE kredileri | 372.391,54 | 372.391,54 |

Not: V3 ve V5 aynı tabloların farklı gruplanmasıdır (gruplama sırasında satır kaybı/çoğalması olmadığını
gösterir); asıl bağımsız kanıtlar ledger tabanlı V1, V2, V6, V7, V8, V10, V11'dir.

## Sonuç örnekleri ve yorum

- **Q01** (`@min_sales = 300`, 20 satır): en yüksek net gelir oyun 81 (*Ancient Nexus 0081*, 1.481 satış,
  62.775,19 net). Ortalama komisyon oranı 29,20–30,00 arasında değişiyor: oran satış anında snapshot olduğu
  için ayar değişiklikleri geçmiş satışlara yansımıyor.
- **Q02** (12 tür): Sports en çok oynanan tür (79.966 oturum, 161.966 saat). Aktif sahip oranı tüm türlerde
  %96,9–99,7, ortalama oturum ~121 dk. Bu kadar düzgün dağılım **sentetik veri üretecinin** tekdüze
  dağılımından kaynaklanır; gerçek kullanıcı davranışı olarak yorumlanmamalı.
- **Q03** (`@min_trades = 50`): en yüksek hacimli türler pazar ortalamasının 1,3–1,5 katı fiyatla satılıyor;
  efektif komisyon ~%29–30, ilan ortalama 1,2–1,6 günde satılıyor.
- **Q04** (her kayıt ayı için ilk 3, 21 satır): en çok harcayan oyuncuların harcamasının büyük kısmı oyun
  lisansı; hepsi en üst çeyrekte (`spend_quartile = 1`) ve ortalamanın üstünde.
- **Q05** (1.852 satır, 2025-01 … 2026-11): her yayıncı için aylık gelir, önceki aya göre büyüme %, kümülatif
  gelir ve 3 aylık hareketli ortalama. Son kümülatif değer V10 ile yayıncı cüzdan bakiyesine eşit.
- **Q06** (20 satır): satışı olan 4.894 oyuncunun 1.994'ü satıcı ortalamasının (76,09) üzerinde kazanıyor.

## Süreler (yalnız bilgi amaçlı)

Python `subprocess` ile `mysql` istemcisi üzerinden 5 çalıştırma; ilki ısınma, kalan 4'ün medyanı.
Süreler istemci başlatma ve sonuç aktarımını içerir; plan/indeks analizi ve `EXPLAIN ANALYZE` [index-benchmark.md](index-benchmark.md) içindedir. Q06 bu tabloda yoktur.

| Sorgu | İlk | Isınmış medyan | Min–max |
|---|---|---|---|
| Q01 | 0,423 s | 0,429 s | 0,356–0,434 s |
| Q02 | 3,317 s | 3,347 s | 3,307–3,348 s |
| Q03 | 0,666 s | 0,602 s | 0,531–0,612 s |
| Q04 | 1,682 s | 1,718 s | 1,597–1,820 s |
| Q05 | 0,490 s | 0,414 s | 0,359–0,460 s |

Q02 (350.000 oturum × tür JOIN, iki `COUNT(DISTINCT)`) ve Q04 (472.469 ledger satırı) ilk beş sorgunun en pahalı ikisidir.

## Sınırlamalar

- Q05'te `LAG` "bir önceki satışlı ayı" karşılaştırır. 1.852 satırın 5'inde yayıncının arada satışsız bir ayı
  var; bu satırlarda `growth_pct` iki ay öncesine göredir. Takvim CTE'si ile boş aylar doldurulabilir.
- HAVING eşikleri (`@min_sales`, `@min_trades`) bu veri hacmine göre seçildi; parametre olarak değiştirilebilir.
- Sonuçlar sentetik veriye aittir; iş yorumu yalnız sorgu mantığını göstermek içindir.
