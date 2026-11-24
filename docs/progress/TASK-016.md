# TASK-016 — 5 gelişmiş analitik SQL + doğrulama

- **Durum:** DONE (sorgular ve 10 çapraz doğrulama gerçek veride çalıştı; PR incelemesi bekliyor)
- **Uygulayan / tarih:** Yunus (Claude Code yardımıyla); 2026-11-24
- **İlgili plan ve karar:** `docs/plans/04-academic-db.md` TASK-016; `docs/data-and-performance.md` §5; R-13; D-09
- **Branch / commit / PR:** `feature/TASK-016-analytic-queries`; commit `3d73eb7`; [PR #14](https://github.com/YunusEmre113/gamehub-bil372/pull/14)

## Yapılan işler

- [x] `database/queries/Q01.sql` … `Q05.sql`: her biri ≥3 tablo JOIN; toplamda GROUP BY, HAVING, skaler alt sorgu, CTE ve window (`RANK`, `NTILE`, `LAG`, kümülatif `SUM`, `ROWS` çerçeveli `AVG`, adlı `WINDOW`).
- [x] `database/queries/validate_queries.sql`: 10 çapraz kontrol (ledger, cüzdan bakiyesi ve satış tablolarından bağımsız hesap).
- [x] Gerçek çıktılar `database/queries/results/` (Q01–Q05 ve doğrulama).
- [x] Rapor metni, özellik matrisi, sonuç yorumu, süreler ve sınırlamalar: `docs/academic/TASK-016-queries.md`.
- [x] Bu makinede `gamehub_synth` yoktu; kullanıcı DBeaver'da boş şemayı oluşturup izole test hesabına yalnız bu şemada yetki verdi, ardından kullanıcı onayıyla TASK-015 üreticisi çalıştırıldı.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `database/queries/Q01.sql`–`Q05.sql` | 5 analitik sorgu | R-13 |
| `database/queries/validate_queries.sql` | V1–V10 | Sonuç doğrulaması |
| `database/queries/results/*.txt` | gerçek çıktı | Rapor kanıtı |
| `docs/academic/TASK-016-queries.md` | matris, doğrulama, yorum | Son rapor kaynağı |

## Kabul kriterleri

- [x] Q01–Q05, her biri ≥3 tablo JOIN
- [x] Gelişmiş SQL özellik matrisi (subquery, GROUP BY/HAVING, CTE, window)
- [x] Çift sayım önlendi ve kanıtlandı (V7, V8)
- [x] Gerçek sonuçların doğrulaması (10/10 OK)

## Test/kanıt

| Komut veya gözlem | Durum (PASSED/FAILED/NOT_RUN) | Sonuç/kanıt |
|---|---|---|
| Kullanıcı (DBeaver, root): `CREATE DATABASE IF NOT EXISTS gamehub_synth ...; GRANT ALL PRIVILEGES ON gamehub_synth.* TO gamehub_task004_runner@localhost` | PASSED (kullanıcı bildirimi + `SHOW GRANTS`) | Yetki yalnız `gamehub_synth`; şema başta boştu |
| `python -m unittest database/scripts/test_generate_data.py` | PASSED | 7 test OK |
| `python database/scripts/generate_data.py --db-config <scratchpad cnf> --init-schema --scale 1.0` (kullanıcı onayıyla, 2026-11-24) | PASSED | 1.089.658 satır, 48,8 sn; `AUDIT: PASSED`; negatif kısıt denemeleri reddedildi. Bağlantı dosyası repo dışında (scratchpad) |
| `mysql ... gamehub_synth < database/queries/validate_queries.sql` | PASSED | 10/10 OK (`results/validation.txt`) |
| `mysql ... -t < Q0X.sql` (5 sorgu) | PASSED | Q01 20, Q02 12, Q03 20, Q04 21, Q05 1.852 satır |
| Python ile 5'er çalıştırma süresi | PASSED | Isınmış medyan: Q01 0,43 s, Q02 3,35 s, Q03 0,60 s, Q04 1,72 s, Q05 0,41 s (istemci dahil) |
| `EXPLAIN ANALYZE` / indeks karşılaştırması | NOT_RUN | TASK-017 (Murat) kapsamı |

## Veri/şema ve güvenlik etkisi

`gamehub` ve `gamehub_task001_test`'e dokunulmadı. DDL yalnız yeni ve boş `gamehub_synth` içinde, kullanıcının açık onayıyla `database/schema.sql` ile aynı tablolar için çalıştı. Parola repoya veya sonuç dosyalarına yazılmadı (kontrol edildi). Sorgular salt okunurdur.

## Bilinen sorunlar ve devam adımı

- Q05 `LAG` satışsız ayları atlar (1.852 satırın 5'i); belgede açıklandı.
- Q02'deki %97–99 aktif sahip oranı sentetik verinin tekdüze dağılımından kaynaklanır.
- Sonraki: TASK-017 (Murat) bu SQL'ler ve aynı seed'li veriyle plan/indeks ölçümü yapabilir. En pahalı iki sorgu Q02 ve Q04.
