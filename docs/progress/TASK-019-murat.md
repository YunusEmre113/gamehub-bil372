# TASK-019 — Son rapor (Murat payı)

- **Durum:** IN_PROGRESS (Murat bölümlerinin metni yazıldı; ekran görüntüleri, Yunus bölümleri ve birleştirme bekliyor)
- **Uygulayan / tarih:** Murat (Claude Code yardımıyla); 2026-11-25
- **İlgili plan ve karar:** `docs/plans/05-integration-delivery.md` TASK-019; `docs/delivery.md` rapor iskeleti; D-22
- **Branch / commit / PR:** `feature/TASK-019-report-murat`

## Yapılan işler

- [x] `docs/report/TASK-019-murat-sections.md`: §5.A ortam, §5.B view'lar, §5.C GRANT/REVOKE (gerçek +/- deneme tablosu), §5.D seed ve bulk veri (14 tablo gerçek satır sayıları, 28 denetim, batch), §5.E indeks + EXPLAIN ANALYZE tablosu, §6.A envanter/pazar/wallet demo anlatımı ve FIN test kanıtları.
- [x] Her sayı mevcut kanıt dosyalarından alındı (`docs/progress/TASK-014/015/017/018-murat.md`, `database/benchmarks/`); yeni ölçüm uydurulmadı.
- [x] D-22: pay bölüşümü kaydedildi.

## Kabul kriterleri (Murat payı)

- [x] Murat'a ayrılan rapor bölümleri gerçek gözlem ve çıktıyla yazıldı
- [x] Ekran görüntüleri: 8 adet çalışan uygulamadan alındı, rapora yerleştirildi (`docs/report/screenshots/`)
- [ ] Yunus bölümleriyle tek rapor (PDF/DOCX) halinde birleştirme — TASK-019 ortak kısmı

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| Rapor metnindeki sayıların kaynak dosyalarla karşılaştırılması (satır sayıları, benchmark medyanları, GRANT çıktıları) | PASSED (elle) | Değerler TASK-014/015/017/018 kayıtlarıyla aynı |
| Ekran görüntüleri (alice/bob pazar akışı, cüzdan, admin) — 2026-11-26 | PASSED (Murat çekti, Claude gözle doğruladı) | 8 PNG; bakiyeler tutarlı: bob 100.00→90.00, alice 100.00→107.00 |

## Veri/şema ve güvenlik etkisi

Yalnız dokümantasyon. Kod, şema ve veri değişmedi; parola/secret yok.

## Bilinen sorunlar ve devam adımı

- Yunus'un bölümleri (EER, BCNF, Q01–Q05, katalog/satın alma/kütüphane) ve ortak bölümler (giriş, gereksinim, sonuç, referanslar) henüz yok.
- TASK-019 `DONE` için TASK-018 (Yunus payı) ve tam rapor birleşimi gerekir.

## Ek (2026-11-27): ekran görüntülerinin yenilenmesi ve seed saat dilimi düzeltmesi

- Arayüz PR #21 ile değiştiği için görüntüler yeniden çekildi (9 PNG: 01–05, 06a, 06b, 07, 08); rapor tablosu güncellendi.
- **Bulunan hata (TASK-005 seed'i):** `demo_seed.sql` `DATETIME` değerlerini istemcinin yerel saatinde (UTC+3) yazıyor, uygulama UTC okuyordu; seed kayıtları 3 saat ileride görünüyor ve ledger sırası ters çıkıyordu. Düzeltme: script başında `SET time_zone = '+00:00'`.
- Regresyon testi `seedWritesUtcTimestampsEvenWhenClientSessionIsNotUtc`: düzeltmesiz FAILED (5 kayıt), düzeltmeyle PASSED.
- `mvn test` (izole `gamehub_task001_test`) PASSED 123/123 (2026-11-27). Şema değişikliği yok; daha önce seed'lenmiş şemalardaki kayıtlar kendiliğinden düzelmez.
- Ekran görüntüsü veritabanı `gamehub_shots` Murat tarafından kendi oturumunda kuruldu.
