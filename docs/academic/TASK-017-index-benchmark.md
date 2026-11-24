# TASK-017 — Index / EXPLAIN ANALYZE karşılaştırması

Son raporun "indeks ve performans" bölümüne kaynak metin. Ham veri: `database/benchmarks/task017_timings.csv`,
tam planlar: `database/benchmarks/task017_plans.txt`, harness: `database/benchmarks/run_benchmark.py`.

## Metodoloji

- **Ortam:** MySQL 8.0.46 (InnoDB), yerel makine, izole `gamehub_synth` (seed 372, ölçek 1.0): `game_purchases` 100.000,
  `game_sessions` 350.000, `wallet_entries` 472.469, `market_trades` 40.000 satır.
- **Sorgular:** TASK-016'daki Q01–Q05, parametreler aynı (`@min_sales=300`, `@min_trades=50`).
- **Karşılaştırma:** (A) `default` — optimizer'ın kendi seçtiği plan, şemadaki mevcut indeksler açık; (B) `ignore_*` — aynı SQL'de yalnız
  `IGNORE INDEX (...)` ipucu eklenmiş. **Şemada hiçbir indeks eklenmedi/silinmedi, DDL çalıştırılmadı.**
- **Ölçüm:** her varyant 6 kez `EXPLAIN ANALYZE` ile çalıştırıldı; 1. çalıştırma ısınma (buffer pool), tabloya girmez; 5 ölçümün medyanı
  raporlanır. Süre = en üst plan düğümünün `actual time` bitiş değeri (ms). Her sorgu için B planının gerçekten farklı erişim yolu
  kullandığı plan metninden doğrulandı (tablo aşağıda). Bağımsız "soğuk cache" (sunucu yeniden başlatma) denenmedi; yalnız ilk
  çalıştırma (ısınma) süresi kaydedildi.

## Sonuçlar (medyan, ms; ± = 5 ölçümün standart sapması)

| Sorgu | A: varsayılan (indeksli) | B: indeks yok sayıldı | Fark | B planında değişen erişim yolu |
|---|---|---|---|---|
| Q01 | 1221 ± 27 | 2229 ± 66 | indeks **1,83× hızlı** | `idx_game_purchases_game_date` index lookup (500 döngü) → `game_purchases` tam tarama + hash join |
| Q02 | 10527 ± 194 | 11539 ± 303 | indeks ~%10 hızlı | yalnız `owners` CTE'sindeki `game_purchases` araması hint'lendi (`play` CTE'si 350k oturumu tam tarar ve PK ile birleşir) |
| Q03 | 2387 ± 25 | 1721 ± 41 | indeks **yavaş**: ipucu ile 1,39× hızlı | `idx_market_listings_item` ve `uq_market_trades_listing` nested-loop araması (60k + 54k arama) → hash join |
| Q04 | 4785 ± 50 | 4727 ± 175 | fark yok (gürültü içinde) | plan değişmedi: `wallet_entries` zaten tam taranıyor, `idx_wallet_entries_wallet_date` varsayılanda kullanılmıyor |
| Q05 | 1163 ± 22 | 2161 ± 66 | indeks **1,86× hızlı** | Q01 ile aynı: index lookup → tam tarama + hash join |

İlk (ısınma) çalıştırma süreleri: Q01 1386/2006, Q02 11507/13853, Q03 2623/1916, Q04 4962/4897, Q05 1208/2130 ms (A/B); ısınma
ile ölçüm arasındaki fark küçüktür, veri buffer pool'a sığmaktadır.

## Yorum

1. **Q01 ve Q05:** `game_purchases(game_id, purchased_at)` indeksi, tüm tabloyu (100k) hash join için okumaya göre yaklaşık 1,8×
   daha hızlı. Bu iki sorgu tablonun tamamını topladığı için kazanç sınırlı; ölçülen fark sunucu içi süredir (istemci hariç).
2. **Q03 — indeks kazandırmadı:** sorgu 40.000 işlemin tamamını birleştirir. Satır başına rastgele indeks araması (~114k arama)
   hash join'den yavaş çıktı; optimizer'ın varsayılan seçimi bu veride en hızlı plan değil. `IGNORE INDEX` yalnız deneysel
   karşılaştırmadır, uygulamada kalıcı ipucu önerilmez. Düşük seçicilikte (çoğu satır okunuyorsa) indeks yararsız olabilir.
3. **Q02:** süreyi `play` CTE'si domine eder (350k oturum taraması + 662k satırlık sıralama/gruplama). Mevcut indekslerin
   bunu hızlandıracak bir erişim yolu yok; yalnız `owners` tarafı hint'lendi, bu yüzden fark küçük.
4. **Q04:** mevcut indeksler etkisiz; plan zaten `wallet_entries` tam taramasıdır. Bu sorguyu hızlandırmak yeni bir indeks gerektirir
   (örn. filtre sütunlarını kapsayan bileşik indeks). **Böyle bir indeks denenmedi**: indeks eklemek `CREATE INDEX` DDL'idir ve onay
   gerektirir. Ölçülmeyen bir kazanç yazılmaz.

## Sınırlar

Tek makine, tek veri üretimi (seed 372), 5 ölçüm; ölçümler sunucu içi `EXPLAIN ANALYZE` süresidir (`EXPLAIN ANALYZE` kendi
enstrümantasyon yükünü ekler, mutlak değerler düz çalıştırma sürelerinden yüksek olabilir; kıyaslar aynı yükle yapıldığı için
oransal olarak geçerlidir). Optimizer maliyeti ≠ duvar saati; planlarda `cost` ve gerçek süre ayrı okunmalıdır.
