# Son rapor — Murat bölümleri (TASK-019)

> **Yerine geçti:** bu parça metin artık [final/rapor.md](final/rapor.md) içindeki tam rapora işlendi (2026-11-28). Teslim metni oradadır.

Bu dosya son raporun **§5 alt bölümleri** (view'lar, GRANT/REVOKE, seed/bulk veri, indeksler ve EXPLAIN ANALYZE) ile **§6'daki envanter / pazar / wallet demo anlatımı** için kaynak metindir. Her sayı ve çıktı repodaki gerçek bir kanıt dosyasından alınmıştır (dosya yolu ilgili yerde). Ölçülmeyen veya çalıştırılmayan hiçbir şey sonuç olarak yazılmadı. Pay bölüşümü: D-22. Kapsam dışı (Yunus): EER, mantıksal şema/BCNF, analitik sorgu metinleri, katalog/satın alma/kütüphane anlatımı.

---

## 5.A Veritabanı ortamı

- **DBMS:** MySQL 8.0.46, InnoDB, 14 tablo (`database/schema.sql`). Uygulama katmanı Spring Boot (Java 21) + **JdbcTemplate** ile açık SQL; JPA/Hibernate kullanılmadı.
- **İzole ortamlar:** üç ayrı şema kullanıldı; hiçbir test veya ölçüm gerçek geliştirme şemasında çalışmadı: `gamehub_task001_test` (entegrasyon testleri, DML yetkili test hesabı), `gamehub_synth` (sentetik büyük veri, benchmark, view/GRANT denemeleri), `gamehub_clean_check` (boş şemadan kurulum doğrulaması).

## 5.B View'lar (R-11)

Kaynak: `database/views/views.sql` (`CREATE OR REPLACE`, tablo oluşturmaz, veri değiştirmez). Hiçbir view `users.email` veya `users.password_hash` göstermez.

| View | Amaç | Gerçek sonuç (`gamehub_synth`) |
|---|---|---|
| `v_game_sales_summary` | Oyun başına satış adedi, brüt gelir, platform komisyonu, yayıncı payı, son satış zamanı | 500 satır (oyun sayısı); `SUM(purchases)` = 100.000 = `game_purchases` satır sayısı |
| `v_market_trade_history` | Pazar işlem geçmişi: oyun, eşya türü/nadirlik, satıcı, alıcı, fiyat, komisyon, satıcı payı | 40.000 satır (= `market_trades`) |
| `v_wallet_reconciliation` | Cüzdan bakiyesi ile ledger toplamının farkı (0.00 olmalı) | 5.100 cüzdan, **0 uyumsuzluk** |

Kanıt: `docs/progress/TASK-014.md`; 2026-11-25'te rapor hesabı üzerinden yeniden okunup doğrulandı (500 / 40000 / 0 uyumsuzluk).

## 5.C GRANT / REVOKE (R-06)

Uygulama düzeyindeki yetkilendirme (admin, yayıncı sahibi, oyuncu, SYSTEM giriş yapamaz) Spring Security'dedir; aşağıdaki yetkiler bundan **ayrı olarak MySQL düzeyindedir**. Kaynak: `database/security/roles_and_grants.sql`.

| Rol / hesap | Yetki ilkesi |
|---|---|
| `gamehub_app_role` (hesap: `gamehub_app_demo`) | Yalnız DML. `wallet_entries` **append-only**: önce geniş DML verilip `REVOKE UPDATE, DELETE` ile geri alındı. `game_purchases` ve `market_trades` değiştirilemez (yalnız SELECT, INSERT). DDL yok. |
| `gamehub_report_role` (hesap: `gamehub_report_demo`) | Yalnız üç view üzerinde SELECT; temel tablolara erişim yok. `users` için SELECT önce verilip REVOKE edildi (e-posta/parola hash'i orada). |

Gerçek deneme çıktısı (`database/security/verify_app.sql`, `verify_report.sql`, 2026-11-25, `gamehub_synth`):

| Hesap | Deneme | Beklenen | Sonuç |
|---|---|---|---|
| app | `SELECT users` | izinli | 5000 satır |
| app | `UPDATE wallets` | izinli | başarılı |
| app | `UPDATE wallet_entries` | reddedilmeli | `ERROR 1142` |
| app | `DELETE wallet_entries` | reddedilmeli | `ERROR 1142` |
| app | `DELETE game_purchases` | reddedilmeli | `ERROR 1142` |
| app | `DROP TABLE` ve `CREATE TABLE` | reddedilmeli | ikisi de `ERROR 1142` |
| report | `v_game_sales_summary` / `v_market_trade_history` / `v_wallet_reconciliation` | izinli | 500 / 40000 / 0 uyumsuzluk |
| report | `SELECT users`, `SELECT wallets`, view üzerinden `UPDATE`, `INSERT games` | reddedilmeli | dördü de `ERROR 1142` |

Sınırlama: roller yalnız izole `gamehub_synth` şemasında kuruldu; uygulamanın kendisi testlerde `gamehub_test` hesabıyla çalıştı. Rollerin gerçek geliştirme şemasına uygulanması ayrı onay gerektirir ve yapılmadı.

## 5.D Seed ve toplu (bulk/batch) veri yükleme (R-12)

**Demo seed** (`database/seed/demo_seed.sql`): idempotent, yıkıcı olmayan. SYSTEM (`login_enabled=FALSE`, platform komisyon cüzdanı), admin, 5 oyuncu, 2 yayıncı ve cüzdanları, türler, oyunlar, eşya türleri, tekil envanter kopyaları ve oyunculara 100.00 DEMO_TOPUP. Boş şemada iki kez çalıştırıldığında sayılar aynı kaldı (2026-11-25, `gamehub_clean_check`): users 9, wallets 11, games 6, inventory_items 12, wallet_entries 5.

**Sentetik veri üreteci** (`database/scripts/generate_data.py`, yalnız Python standart kütüphanesi): sabit seed (372) ile deterministik model, çok satırlı batch INSERT (batch = 2000), FK sırasıyla üretim. Güvenlik: şema adı `synth` içermiyorsa çalışmaz, dolu tabloya yüklemez, DELETE/TRUNCATE yok. Tam ölçek yükleme: toplam **1.089.658 satır, 780 sn** (`database/benchmarks/TASK-015-full-load-report.txt`).

| Tablo | Satır |
|---|---|
| users | 5.000 |
| publishers | 100 |
| genres | 12 |
| games | 500 |
| game_genres | 977 |
| game_purchases | 100.000 |
| **game_sessions** | **350.000** |
| item_types | 1.500 |
| inventory_items | 60.000 |
| market_listings | 54.000 |
| market_trades | 40.000 |
| wallets | 5.100 |
| **wallet_entries** | **472.469** |
| platform_settings | 2 |

R-12 hacim denetimi: `game_sessions` ≥ 250.000 OK, `wallet_entries` ≥ 250.000 OK, 350k hedefi OK. Yükleme süreleri: `game_sessions` 28,7 sn, `wallet_entries` 715,2 sn (en yavaş tablo; 6 ikincil indeks ve 4 FK taşır, sürenin nedeni ayrıca ölçülmedi).

**Bütünlük denetimi** (`database/scripts/audit_data.sql`): 33 ihlal sayımının **tamamı 0**; örnekler: `price_paid = commission + payout` ihlali 0, komisyon yuvarlama ihlali 0, negatif bakiye 0, bakiye ≠ ledger toplamı 0, 3 bacaklı ve sıfır toplamlı olmayan ledger 0, aktif ilan satıcısı ≠ sahip 0, tek eşyaya birden çok aktif ilan 0. Ayrıca 10 negatif kısıt denemesi (UNIQUE 1062, CHECK 3819, FK 1452) reddedildi. Sonuçlar tekrar üretilebilir: aynı seed ve ölçek aynı digest'i verir (`09db61d2…c563f56`).

## 5.E İndeksler ve EXPLAIN ANALYZE kıyasları (R-14)

Tam metodoloji ve yorum: `docs/academic/TASK-017-index-benchmark.md`; ham veri `database/benchmarks/task017_timings.csv`, planlar `task017_plans.txt`.

**Yöntem:** Yunus'un Q01–Q05 sorguları, `gamehub_synth` verisi (100k satın alma, 350k oturum, 472k ledger, 40k trade) üzerinde, aynı SQL ve parametrelerle iki erişim yoluyla `EXPLAIN ANALYZE` edildi: (A) optimizer'ın seçtiği plan, mevcut indeksler açık; (B) yalnız `IGNORE INDEX` ipucu eklenmiş aynı sorgu. Şemada indeks eklenmedi veya silinmedi. Her varyant 6 kez çalıştırıldı; ilki ısınma ve ölçüme dahil değil, 5 ölçümün medyanı alındı.

| Sorgu | A: varsayılan (ms) | B: indeks yok sayıldı (ms) | Gözlem |
|---|---|---|---|
| Q01 | 1221 | 2229 | indeks ~1,8× hızlı (index lookup → tam tarama + satır başına PK araması) |
| Q02 | 10527 | 11539 | indeks ~%10 hızlı; yalnız `owners` CTE'sine uygulandı, süreyi 350k oturum taraması domine ediyor |
| Q03 | 2387 | 1721 | **indeks daha yavaş**: varsayılan planın birleştirme sırası 60k kopya ve 54k ilanı dolaşıyor |
| Q04 | 4785 | 4727 | fark yok; plan `wallet_entries` tam taramasında kalıyor, mevcut indeks kullanılmıyor |
| Q05 | 1163 | 2161 | indeks ~1,9× hızlı |

**Dürüst sonuç:** İndeks her zaman kazandırmadı. Bir tablonun neredeyse tamamını okuyan sorgularda (Q03) optimizer'ın seçtiği birleştirme sırası, satış tablosundan başlayan sıradan yavaş çıktı. Q04 için yeni bir indeks denenmedi (`CREATE INDEX` DDL'i onay gerektirir), bu yüzden ona dair bir kazanç iddia edilmiyor. Süreler `EXPLAIN ANALYZE` enstrümantasyonunu içerir; oranlar geçerlidir, mutlak değerler düz çalıştırmadan yüksek olabilir. Soğuk cache (sunucu yeniden başlatma) ölçülmedi.

## 6.A Envanter, pazar ve wallet demo anlatımı

Sözleşmeler: `docs/interfaces.md`. Para ve oranlar iki ondalıklı string, ID'ler string, zamanlar UTC.

**Ön durum (seed):** oyuncular 100.00 bakiyeyle başlar (demo topup); seed'de her oyuncuda tekil envanter kopyaları vardır (loot yok, D-14). Komisyon oranları `platform_settings` içindedir (test ortamında oyun ve pazar için 30.00).

1. **Envanter:** oyuncu giriş yapar, `GET /api/inventory` yalnız kendi eşya kopyalarını döner.
2. **İlan oluşturma:** `POST /api/market/listings {inventoryItemId, price}`. Fiyat 0.01–9999999999.99, tam 2 ondalık. Sunucu o anki pazar komisyon oranını ilana kilitler (`commission_rate_locked`). Başkasının eşyası → 404; zaten aktif ilanı olan eşya → 409 `CONFLICT`; ilan iptali yalnız satıcı tarafından (yabancı → 403, aktif olmayan → 409 `LISTING_NOT_ACTIVE`).
3. **Satın alma:** başka bir oyuncu `POST /api/market/listings/{id}/purchase` çağırır. Tek atomik transaction: kilitler (eşya → ilan → cüzdanlar artan ID sırasıyla) alındıktan sonra ilanın ACTIVE, satıcının hâlâ sahip ve alıcının ≠ satıcı olduğu **tekrar** doğrulanır; `market_trades` yazılır, üç bacaklı ledger yazılır (alıcı −fiyat, satıcı +pay, SYSTEM +komisyon; toplam 0), ilan `SOLD` olur, sahiplik alıcıya geçer. Komisyon = fiyat × oran / 100, `HALF_UP` ile 2 haneye yuvarlanır; pay = fiyat − komisyon (örnek: 19.99 fiyat, %30 oran → 6.00 komisyon, 13.99 pay).
4. **Cüzdan:** `GET /api/wallet` bakiyeyi, `GET /api/wallet/entries` en yeni hareket önce olacak şekilde sayfalı ledger'ı gösterir. Yeni sahip aynı kopyayı yeniden listeleyebilir; geçmiş trade kayıtları korunur.

**Negatif senaryolar ve gerçek test kanıtları** (`mvn test`, izole `gamehub_task001_test`, 2026-11-27, 123/123 PASSED):

| Senaryo | Sonuç | Test |
|---|---|---|
| FIN-05: iki alıcı aynı ilana yarışır | tam 1 trade, 3 ledger satırı, diğer alıcı `LISTING_NOT_ACTIVE`, kaybedenin bakiyesi değişmez | `twoConcurrentBuyersProduceExactlyOneTrade` |
| FIN-06: satıcı kendi ilanını alır | 409 `CONFLICT`, hiçbir değişiklik yok | `ruleViolationsAreRejectedWithoutChanges` |
| FIN-07: yabancı eşya listele/iptal | 404 / 403, değişiklik yok | `MarketListingMySqlIntegrationTest`, `MarketHttpTest` |
| FIN-08: ortada hata | trade, ledger, bakiye ve sahiplik tam rollback | `failureAfterPostingRollsBackTradeLedgerBalancesAndOwnership` |
| FIN-09: demo topup yalnız admin | admin topup ledger yazar; normal kullanıcı 403 | `AdminMySqlIntegrationTest`, `AdminHttpTest` |
| FIN-10: oran sonradan değişir | eski ilan kilitli oranla satılır | `settingChangeAfterListingDoesNotAffectTheLockedRate` |
| FIN-11: çapraz eşzamanlı işlemler | 15 turda deadlock yok, 30 trade, 90 ledger satırı, toplam para korunur, ledger = bakiye | `crossedConcurrentTradesOnTheSameWalletsNeitherDeadlockNorDoubleDebit` |

Yetersiz bakiye `409 INSUFFICIENT_FUNDS` döner ve hiçbir kısmi değişiklik bırakmaz.

### Ekran görüntüleri (2026-11-27, çalışan uygulama, izole demo şeması `gamehub_shots`)

Görüntüler gerçek uygulamadan alınmıştır (backend + `npm run dev`, demo seed hesapları). Aynı gün, aynı seed ve aynı senaryo adımlarıyla iki turda çekildi: cüzdan hareket saatlerini gösteren 02, 04, 06b ve 07, seed saat dilimi hatası düzeltildikten sonraki turdandır. Dosyalar `docs/report/screenshots/` altındadır.

| # | Dosya | Ne gösteriyor |
|---|---|---|
| 1 | `01-giris.png` | Giriş yapılmamış ana sayfa: karşılama metni, giriş kartı (kayıt bağlantısıyla) ve herkese açık Katalog (6 oyun) |
| 2 | `02-alice-once.png` | alice: Cüzdan bakiye 100.00, tek hareket "Demo bakiye yükleme"; boş Kütüphane |
| 3 | `03-ilan-olusturuldu.png` | alice Vanguard Helmet'i 10.00'a, Wanderer Cloak'ı 500.00'a listelemiş: eşyalar "ilanda", Pazar'da iki ilan komisyon %30.00 (kilitlenen oran) ve "İptal et" düğmesiyle |
| 4 | `04-bob-once.png` | bob: satın almadan önce Cüzdan 100.00 |
| 5 | `05-yetersiz-bakiye.png` | bob 500.00'lık ilanı almayı dener: kırmızı kutuda "Yetersiz bakiye." (negatif senaryo, iki ilan da yerinde) |
| 6 | `06a-satin-alma.png` | bob 10.00'lık ilanı alır: "satın alındı: 10.00"; envanterinde ikinci Vanguard Helmet; 10.00'lık ilan Pazar'dan kalkar |
| 7 | `06b-bob-sonra.png` | bob: Cüzdan 90.00, en üstte "Pazar işlemi −10.00" |
| 8 | `07-alice-sonra.png` | alice: Cüzdan 107.00, en üstte "Pazar işlemi +7.00" |
| 9 | `08-admin-topup.png` | Admin paneli: oyun ve pazar komisyonu (%30.00), demo bakiye yükleme, kullanıcı listesi ve hesap kapatma |

![giriş](screenshots/01-giris.png)
![alice önce](screenshots/02-alice-once.png)
![ilan oluşturuldu](screenshots/03-ilan-olusturuldu.png)
![bob önce](screenshots/04-bob-once.png)
![yetersiz bakiye](screenshots/05-yetersiz-bakiye.png)
![satın alma](screenshots/06a-satin-alma.png)
![bob sonra](screenshots/06b-bob-sonra.png)
![alice sonra](screenshots/07-alice-sonra.png)
![admin paneli](screenshots/08-admin-topup.png)

**Görüntülerden okunan sonuç (10.00 fiyatlı ilan, %30 pazar komisyonu):** alıcı bob 100.00 → 90.00 (−10.00), satıcı alice 100.00 → 107.00 (+7.00). Fark olan 3.00 platform komisyonudur (10.00 × %30 = 3.00); SYSTEM cüzdanındaki bu bacak ekran görüntülerinde gösterilmedi, aynı tutar `WalletPostingMySqlIntegrationTest` ve `MarketTradeMySqlIntegrationTest` testlerinde SYSTEM cüzdanında doğrulanmıştır. Para korunur: −10.00 + 7.00 + 3.00 = 0.

---

## Bu bölümler için açık / NOT_RUN maddeler

- Q04/Q02 için yeni indeks denemesi: yapılmadı, onay bekliyor.
- Soğuk cache ölçümü: yapılmadı.
- Roller gerçek geliştirme şemasına (`gamehub`) uygulanmadı.
- Ekran görüntüleri alındı (§6.A).
