# TASK-017 — Index / EXPLAIN ANALYZE karşılaştırmaları

- **Durum:** DONE (hint tabanlı karşılaştırma; yeni indeks denemesi onay bekliyor, bkz. Bilinen sorunlar)
- **Uygulayan / tarih:** Murat (Claude Code yardımıyla); 2026-11-25
- **İlgili plan ve karar:** `docs/plans/04-academic-db.md` TASK-017; `docs/data-and-performance.md` §6; R-14
- **Branch / commit / PR:** `feature/TASK-017-index-benchmark`; [PR #17](https://github.com/YunusEmre113/gamehub-bil372/pull/17)

## Yapılan işler

- [x] `database/benchmarks/run_benchmark.py`: Q01–Q05'i varsayılan ve `IGNORE INDEX` varyantlarıyla 6'şar kez `EXPLAIN ANALYZE` çalıştırır (1 ısınma), CSV ve plan çıktısı yazar. DDL yok.
- [x] Ham çıktılar: `database/benchmarks/task017_timings.csv`, `task017_plans.txt`.
- [x] Rapor metni: `docs/academic/TASK-017-index-benchmark.md` (metodoloji, tablo, yorum, sınırlar).

## Kabul kriterleri

- [x] Her sorgu için eşleştirilmiş (A/B) planlar ve gerçek tekrar ölçümleri
- [x] Metodoloji + indeks değerlendirmesi; hızlanmayan sonuçlar (Q03 tersi, Q04 etkisiz) dürüstçe yazıldı

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `python database/benchmarks/run_benchmark.py --db-config database/scripts/synth.cnf` (gerçek `gamehub_synth`, MySQL 8.0.46) | PASSED | 10 varyant × 6 çalıştırma; medyanlar Q01 1221→2229, Q02 10527→11539, Q03 2387→1721, Q04 4785→4727, Q05 1163→2161 ms (A→B) |
| Plan doğrulaması (`task017_plans.txt`) | PASSED | Q01/Q03/Q05 B planında erişim yolu değişti; Q04 değişmedi; Q02 yalnız `owners` CTE'si |
| Yeni geçici indeks denemesi | NOT_RUN | `CREATE INDEX` onay gerektirir (CLAUDE.md §8) |

## Veri/şema ve güvenlik etkisi

Şema ve veri değişmedi (yalnız SELECT / EXPLAIN ANALYZE, `gamehub_synth`). `gamehub` ve test DB'sine dokunulmadı. Bağlantı dosyası (`synth.cnf`) çıktıya yazılmadı.

## Bilinen sorunlar ve devam adımı

- Q04 (ve Q02 `play` CTE) için yeni indeksin etkisi ölçülmedi; Murat onaylarsa `gamehub_synth`'te geçici indeks eklenip ölçülür ve kaldırılır.
- Soğuk cache (sunucu yeniden başlatma) ölçülmedi; yalnız ısınma çalıştırması kaydedildi.
