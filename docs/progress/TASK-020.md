# TASK-020 — Teslim doğrulaması

- **Durum:** IN_PROGRESS (README, tarama ve teslim listesi hazır; Yunus incelemesi, ortak demo provası ve teslim bekliyor)
- **Uygulayan / tarih:** Murat (Claude Code yardımıyla); 2026-11-28
- **İlgili plan ve karar:** `docs/plans/05-integration-delivery.md` TASK-020; `docs/delivery.md`
- **Branch:** `feature/TASK-020-release-murat` (TASK-019 branch'inin üzerinde)

## Yapılan işler

- [x] `README.md` güncel duruma göre yeniden yazıldı (kurulum, çalıştırma, demo hesapları, test, sentetik veri, rapor üretimi).
- [x] Dosya adı ve içerik taraması (güncel dosyalar ve tüm git geçmişi).
- [x] `docs/delivery.md` kontrol listesi gerçek duruma göre işaretlendi; teslim arşivi komutu eklendi.
- [x] OPEN-12 risk kaydı.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| Temiz klonda `mvn test -B` (DB değişkeni yok) | PASSED | 123 test, 0 hata, 58 atlandı (MySQL entegrasyonu); yerel `~/.m2` önbelleği kullanıldı |
| Temiz klonda `npm ci`, `npm test`, `npm run build` | PASSED | 31/31; build tamam |
| Temiz klonda üretici testleri ve `--dry-run --scale 1.0` | PASSED | 7/7; digest `09db61d2…c563f56` (rapordakiyle aynı) |
| İzlenen dosya adları (`.env`, `*.cnf`, anahtar, dump, `target/`, `node_modules/`) | PASSED | Yalnız `.env.example` |
| En büyük izlenen dosyalar | PASSED | Rapor PDF 1,2 MB; büyük dump yok |
| Yerel parola değerlerinin tüm git geçmişinde aranması (değerler yazdırılmadan) | FAILED | Bir yerel parola `synth_setup_root.sql`'in eski bir sürümünde (OPEN-12). Token ve özel anahtar kalıbı bulunmadı |
| `git archive` ile teslim paketi | PASSED | 2,1 MB; `.git`, `.env`, `synth.cnf` yok; şema ve rapor içinde |
| README'deki root gerektiren kurulum komutları | NOT_RUN | Bu oturumda root yok; aynı şema+seed yöntemi 25 Kasım'da Murat tarafından çalıştırıldı |
| Ortak demo provası, teslim | NOT_RUN | Ekip |

## Veri/şema ve güvenlik etkisi

Kod, şema ve veri değişmedi. Güvenlik bulgusu: OPEN-12 — Murat teyidiyle (deneme amaçlı parola, yalnız yerel DB, özel repo) 2026-11-28'de kabul edilip kapatıldı.

## Açık noktalar

- OPEN-10 (demo günü), teslim biçimi ve yapay zekâ beyan kuralı teyit edilmeli.
- `docs/requirements.md` durum sütunu güncel değil; kanıtlar progress dosyalarında ve rapordadır.
