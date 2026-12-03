# İndeks / EXPLAIN ANALYZE karşılaştırması

Ham veri: `database/benchmarks/timings.csv`,
tam planlar: `database/benchmarks/plans.txt`, ölçüm betiği: `database/benchmarks/run_benchmark.py`.

## Metodoloji

- **Ortam:** MySQL 8.0.46 (InnoDB), yerel makine, izole `gamehub_synth` (seed 372, ölçek 1.0): `game_purchases` 100.000,
  `game_sessions` 350.000, `wallet_entries` 472.469, `market_trades` 40.000 satır.
- **Sorgular:** Q01–Q06, parametreler aynı (`@min_sales=300`, `@min_trades=50`).
- **Karşılaştırma:** (A) `default` — optimizer'ın kendi seçtiği plan, şemadaki mevcut indeksler açık; (B) `ignore_*` — aynı SQL'de yalnız
  `IGNORE INDEX (...)` ipucu eklenmiş. **Şemada hiçbir indeks eklenmedi/silinmedi, DDL çalıştırılmadı.**
- **Ölçüm:** her varyant 6 kez `EXPLAIN ANALYZE` ile çalıştırıldı; 1. çalıştırma ısınma (buffer pool), tabloya girmez; 5 ölçümün medyanı
  raporlanır. Süre = en üst plan düğümünün `actual time` bitiş değeri (ms). Her sorgu için B planının gerçekten farklı erişim yolu
  kullandığı plan metninden doğrulandı (tablo aşağıda). Bağımsız "soğuk cache" (sunucu yeniden başlatma) denenmedi; yalnız ilk
  çalıştırma (ısınma) süresi kaydedildi.
- **İstisna:** Q06'nın B varyantı çok uzun sürdüğü için bir kez ve 100 saniye sınırıyla çalıştırıldı.

## Sonuçlar (medyan, ms; ± = 5 ölçümün standart sapması)

| Sorgu | A: varsayılan (indeksli) | B: indeks yok sayıldı | Fark | B planında değişen erişim yolu |
|---|---|---|---|---|
| Q01 | 1221 ± 27 | 2229 ± 66 | indeks **1,83× hızlı** | `idx_game_purchases_game_date` index lookup (500 döngü) → `game_purchases` tam tarama + satır başına `games`/`publishers` PK araması (nested loop) |
| Q02 | 10527 ± 194 | 11539 ± 303 | indeks ~%10 hızlı | yalnız `owners` CTE'sindeki `game_purchases` araması hint'lendi (`play` CTE'si 350k oturumu tam tarar ve PK ile birleşir) |
| Q03 | 2387 ± 25 | 1721 ± 41 | indeks **yavaş**: ipucu ile 1,39× hızlı | birleştirme sırası değişti: eşya türünden başlayan nested loop (60k kopya, 54k ilan) → `market_trades` taramasından başlayan nested loop (PK aramaları) |
| Q04 | 4785 ± 50 | 4727 ± 175 | fark yok (gürültü içinde) | plan değişmedi: `wallet_entries` zaten tam taranıyor, `idx_wallet_entries_wallet_date` varsayılanda kullanılmıyor |
| Q05 | 1163 ± 22 | 2161 ± 66 | indeks **1,86× hızlı** | Q01 ile aynı: index lookup → tam tarama + satır başına PK araması |
| Q06 | 3207 ± 206 | > 100.000 (tamamlanmadı) | indeks **en az 31× hızlı** | ilişkili alt sorgu: `uq_game_purchases_user_game` index lookup (~20 satır) → her satıcı için 100.000 satırlık tam tarama |

İlk (ısınma) çalıştırma süreleri: Q01 1386/2006, Q02 11507/13853, Q03 2623/1916, Q04 4962/4897, Q05 1208/2130 ms (A/B); ısınma
ile ölçüm arasındaki fark küçüktür, veri buffer pool'a sığmaktadır.

## Yorum

1. **Q01 ve Q05:** `game_purchases(game_id, purchased_at)` indeksi, 100k satırı tarayıp her satır için iki PK araması yapmaya
   göre yaklaşık 1,8× daha hızlı (tahmini maliyet Q01 için 30.185 ve 79.963). Bu sorgular tablonun tamamını topladığı için
   kazanç sınırlı; ölçülen fark sunucu içi süredir (istemci hariç).
2. **Q03 — indeksli plan daha yavaş:** varsayılan plan 1.500 eşya türünden başlayıp 60.000 kopya ve 54.000 ilanı dolaştıktan
   sonra 40.000 satışa ulaşıyor; ipuçlu plan doğrudan 40.000 satıştan başlayıp diğer tablolara PK ile gidiyor. Fark
   birleştirme sırasından geliyor. İpuçlu planın tahmini maliyeti de daha düşük (60.191 < 76.139): optimizer bu sırayı
   varsayılan durumda seçmemiş. `IGNORE INDEX` yalnız deneysel karşılaştırmadır, uygulamada kalıcı ipucu önerilmez.
3. **Q02:** süreyi `play` CTE'si domine eder (350k oturum taraması + 662k satırlık sıralama/gruplama). Mevcut indekslerin
   bunu hızlandıracak bir erişim yolu yok; yalnız `owners` tarafı hint'lendi, bu yüzden fark küçük.
4. **Q04:** mevcut indeksler etkisiz; plan zaten `wallet_entries` tam taramasıdır. Bu sorguyu hızlandırmak yeni bir indeks gerektirir
   (örn. filtre sütunlarını kapsayan bileşik indeks). **Böyle bir indeks denenmedi**: bu çalışmada şema
   sabit tutuldu.
5. **Q06:** alt sorgu her satıcı için yeniden çalıştığından `UNIQUE(user_id, game_id)` indeksi belirleyicidir: indeksle bir
   çalışma ~0,1 ms, indeks yok sayılınca ~92 ms. 100 saniyede 5.000 kullanıcının 361'ine ulaşıldı.

## Sınırlar

Tek makine, tek veri üretimi (seed 372), 5 ölçüm; ölçümler sunucu içi `EXPLAIN ANALYZE` süresidir (`EXPLAIN ANALYZE` kendi
enstrümantasyon yükünü ekler, mutlak değerler düz çalıştırma sürelerinden yüksek olabilir; kıyaslar aynı yükle yapıldığı için
oransal olarak geçerlidir). Optimizer maliyeti ≠ duvar saati; planlarda `cost` ve gerçek süre ayrı okunmalıdır.
