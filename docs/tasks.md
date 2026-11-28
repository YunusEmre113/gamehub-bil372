# GameHub görev kayıtları

**Durum:** Gerçek görev durumu aşağıdaki tabloda ve `docs/progress/` kayıtlarında tutulur. TASK-001 kapsamında izole MySQL kontrolü yapıldı; uygulama entegrasyon testleri sonraki görevlerdedir. İlk liderler D-19'da belirlendi; eşit katkı ve her iki üyenin tüm aşamalara katılımı izlenecek. Orijinal kaynak dosyalar değiştirilmedi.

## İş akışı ve tanımlar

- `TODO`: başlanmadı; `IN_PROGRESS`: kod/çıktı üzerinde gerçek iş var; `BLOCKED`: somut engel; `DONE`: tamamlanma kriterleri + test/kanıt + progress kaydı var.
- Bağımlılıkları `DONE` olmayan görevler geliştirme için hazır değildir; açık sözleşmeler `TASK-003` ile netleştirilir.
- Her görev PR'ı: `feature/TASK-XXX-short-name`; PR açıklaması `docs/progress/TASK-XXX.md` bağlantısı içerir. Küçük belgeler tek branch'te toplanabilir; görev ID izlenir.
- `TASK-013`–`TASK-017`, özellik geliştirmeden bağımsız büyük ölçüde paralel yürür; veri şemasının sabit/denetlenmiş olması gerekir.
- Son tarih: **3 Aralık 2026, 23:59**. Tarihler hedef penceredir, gerçekte süre ölçülmedi.

## Görevler, bağımlılıklar ve teslim kriterleri

| ID | İş paketi (başlangıç lideri) | Bağımlılık | Kabul/kanıt (özet) | Durum |
|---|---|---|---|---|
| TASK-001 | Kaynak+14 tablo baseline denetimi / gerçek ortam doğrulama | — | 14 tablo/constraint envanteri, DB bağlantı hedefi, riskleri ve çalıştırılabilen izole testleri raporla; onaysız DDL yok | DONE ([ilerleme](progress/TASK-001.md); [PR #1](https://github.com/YunusEmre113/gamehub-bil372/pull/1)) |
| TASK-002 | Repo, minimal Spring Boot/Vite iskeleti, test altyapısı | — | Tek repo, backend+frontend build/smoke ve yapılandırma örnekleri; gerçek sonuçlar progress'te; PR | DONE ([ilerleme](progress/TASK-002.md); [PR #2](https://github.com/YunusEmre113/gamehub-bil372/pull/2)) |
| TASK-003 | Ortak sözleşmeleri ve açık finans/oturum kararlarını kesinleştirme; ekip görev sahipliği (ortak) | TASK-001, TASK-002 | API/DTO, auth/CSRF, money rounding, lock order ve OPEN-01 **onaylı** v1; görev sahipleri belirli | DONE ([sözleşme](interfaces.md), [kararlar](decisions.md), [ilerleme](progress/TASK-003.md); [PR #3](https://github.com/YunusEmre113/gamehub-bil372/pull/3)) |
| TASK-004 | Spring Security, auth, izin kontrolleri (Yunus) | TASK-002, TASK-003 | register/login/logout/me, BCrypt, session/CSRF, disabled user/SYSTEM tests | DONE ([ilerleme](progress/TASK-004.md), [PR #5](https://github.com/YunusEmre113/gamehub-bil372/pull/5); TASK-005 seed'li demo entegrasyonu sonraki kontrol) |
| TASK-005 | Güvenli demo başlangıç seed'leri ve wallet/bootstrap (Murat) | TASK-001, TASK-002, TASK-003 | demo users/admin/SYSTEM, publisher wallet, başlangıç envanter kopyaları; tekrar çalıştırma stratejisi testli | DONE ([ilerleme](progress/TASK-005.md), [PR #6](https://github.com/YunusEmre113/gamehub-bil372/pull/6)) |
| TASK-006 | Wallet primitive, ledger ve finansal transaction çatısı (Murat) | TASK-003, TASK-005 | kilitli bakiye, 3 hareket, komisyon snapshot, rollback ve BigDecimal testleri | DONE ([ilerleme](progress/TASK-006.md), [PR #7](https://github.com/YunusEmre113/gamehub-bil372/pull/7)) |
| TASK-007 | Katalog, oyun/tür filtreleme, publisher listing ekran/API (Yunus) | TASK-002, TASK-003, TASK-004, TASK-005 | paginated catalog+detail UI/API, ilgili SQL/API testleri | DONE ([ilerleme](progress/TASK-007.md), [PR #12](https://github.com/YunusEmre113/gamehub-bil372/pull/12)) |
| TASK-008 | Oyun satın alma (wallet+license) (Yunus) | TASK-006, TASK-007 | atomic alım, duplicate/yetersiz bakiye, publisher ve SYSTEM credit, negatif test | DONE ([ilerleme](progress/TASK-008.md), [PR #13](https://github.com/YunusEmre113/gamehub-bil372/pull/13)) |
| TASK-009 | Kütüphane, oyun oturumu Oyna/Durdur (Yunus) | TASK-008 | library, süre, açık oturum ve max 8h recovery kuralına uygun testli UI/API | DONE ([ilerleme](progress/TASK-009.md), [PR #15](https://github.com/YunusEmre113/gamehub-bil372/pull/15)) |
| TASK-010 | Envanter ve sabit fiyatlı ilan oluşturma/iptal (Murat) | TASK-004, TASK-005, TASK-003 | seed item görünür, owner/status, tek ACTIVE listing, UI/API testleri | DONE ([ilerleme](progress/TASK-010.md), [PR #9](https://github.com/YunusEmre113/gamehub-bil372/pull/9)) |
| TASK-011 | Pazaryeri satın alma (Murat) | TASK-006, TASK-010 | atomic trade, SOLD, owner transfer, 3 ledger, yarış/rollback testleri | DONE ([ilerleme](progress/TASK-011.md), [PR #10](https://github.com/YunusEmre113/gamehub-bil372/pull/10)) |
| TASK-012 | Publisher/admin işlevleri ve komisyon ayarları (Yunus) | TASK-004, TASK-006, TASK-007 | publisher scope, admin account/topup/settings, uygun testli temel ekranlar | DONE ([ilerleme](progress/TASK-012.md), [PR #16](https://github.com/YunusEmre113/gamehub-bil372/pull/16)) |
| TASK-013 | EER, mantıksal şema, 1NF→BCNF analizleri (Yunus) | TASK-001 | EER şekli, ilişki/kısıtlar, tablo bazlı FD ve normal form gerekçesi; ara raporla tutarlı | DONE ([EER ve ilişkisel model](academic/TASK-013-eer.md), [normalizasyon](academic/TASK-013-normalization.md), [ilerleme](progress/TASK-013.md); [PR #4](https://github.com/YunusEmre113/gamehub-bil372/pull/4)) |
| TASK-014 | MySQL view + GRANT/REVOKE ve yetki kanıtları (Murat) | TASK-001, TASK-002 | en az anlamlı view(lar), role/privileges, güvenli positive/negative test, rapor örneği | DONE ([ilerleme](progress/TASK-014.md), [PR #11](https://github.com/YunusEmre113/gamehub-bil372/pull/11)) |
| TASK-015 | Python reproducible batch data generator + integrity audit (Murat) | TASK-001, TASK-005 | seed, 350k sessions hedefi, 250k+ ana işlem verisi, gerçek sayım, FK/ledger audit, batch kanıtı | DONE ([ilerleme](progress/TASK-015.md); [PR #8](https://github.com/YunusEmre113/gamehub-bil372/pull/8)) |
| TASK-016 | 5 gelişmiş analitik SQL + doğrulama (Yunus) | TASK-001, TASK-015 | Q01–Q05, 3+ JOIN ve gelişmiş SQL özellik matrisi, gerçek sonuçların doğrulaması | DONE ([ilerleme](progress/TASK-016.md), [sorgular](academic/TASK-016-queries.md), [PR #14](https://github.com/YunusEmre113/gamehub-bil372/pull/14)) |
| TASK-017 | Index/EXPLAIN ANALYZE karşılaştırmaları (Murat) | TASK-015, TASK-016 | paired plans + gerçek tekrar ölçümleri, metodoloji + indeks değerlendirmesi | DONE ([ilerleme](progress/TASK-017.md), [PR #17](https://github.com/YunusEmre113/gamehub-bil372/pull/17), [rapor](academic/TASK-017-index-benchmark.md)) |
| TASK-018 | Uçtan uca entegrasyon, concurrency ve demo smoke (ortak) | TASK-008, TASK-009, TASK-011, TASK-012, TASK-014 | P0 test matrisi, API/frontend ve temiz kurulum, açık hatalar net | DONE (Murat payı: [ilerleme](progress/TASK-018-murat.md); Yunus payı: [ilerleme](progress/TASK-018-yunus.md)) |
| TASK-019 | Son rapor: DB tasarımı, yöntem, sonuçlar, ekranlar, kaynaklar (ortak) | TASK-013, TASK-014, TASK-016, TASK-017, TASK-018 | Rehber son rapor başlıkları eksiksiz; gerçek gözlem ve referanslar | IN_PROGRESS (tam rapor yazıldı, Yunus incelemesi bekliyor: [PDF](report/final/GameHub_Son_Rapor.pdf), [kaynak](report/final/rapor.md), [ilerleme](progress/TASK-019.md)) |
| TASK-020 | Release/demonstration/teslim doğrulaması (ortak) | TASK-018, TASK-019 | elektronik kopyalar, demo senaryoları, README kurulum, tarih/teslim kontrolü | IN_PROGRESS (README, secret taraması, teslim listesi hazır; ortak prova ve teslim bekliyor: [ilerleme](progress/TASK-020.md)) |

## Gerçekçi paralellik

- `TASK-001` ve `TASK-002` kısmen paralel başlayabilir; ortak sözleşme kararı `TASK-003` köprüdür.
- `TASK-007`, `TASK-010`, `TASK-013`, `TASK-014` planlı biçimde paralel yürütülebilir (ilgili önkoşullar tamamlanınca).
- `TASK-008` ve `TASK-011` aynı wallet servisini kullandığı için `TASK-006` tamamlanmadan ayrı ayrı fon akışı yazılmaz.
- `TASK-015` erkenden başlatılmalı; `TASK-016` ve `TASK-017` son güne kalmamalı.
- `TASK-019` metni görevler ilerledikçe oluşturulabilir, fakat final `DONE` yalnız kanıtlar tamamlandığında verilir.

## Önerilen teslim penceresi

| Tarih (2026) | Hedef ve koşul |
|---|---|
| 19–21 Kasım | 001–003, kod tabanı ve şema doğrulama, EER/normalizasyon başlangıcı |
| 21–23 Kasım | 004–007, 013–014 paralel, data generator prototipi |
| 23–27 Kasım | 008–011, 015 veri hacmi ve test, erken uçtan uca satın alma |
| 24–30 Kasım | 012, 014–017, rapor kanıtları paralel |
| 30 Kasım–3 Aralık | 018–020, kritik hata düzeltme, rapor/demo/teslim |

Tarihler **taahhüt değil**; proje gerçekten başladığında engeller ve koşullara göre güncellenir. Son raporu son iki güne bırakma.

## Görev sonu zorunlu güncelleme

- `docs/progress/TASK-XXX.md` dosyasını `docs/progress/TEMPLATE.md` ile yaz; gerçek class/fonksiyon/yol referansları.
- Test komutlarını ve sonuçlarını `PASSED/FAILED/NOT_RUN` olarak yaz; `NOT_RUN` olan zorunlu testle görevi DONE yapma.
- Bu tabloda durum ve gerekirse bağımlılıkları güncelle. D-XX/OPEN-XX ile ilişkili mimari değişiklik varsa karar kayıtlarını bağla.
- PR durumu ve risk/eksikler kayıtlı olmadan tamamlanmış sayma.
