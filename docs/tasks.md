# GameHub görev kayıtları

**Başlangıç durumu:** Plan paketindeki tüm görevler `TODO` idi. Gerçek durum aşağıdaki tabloda ve `docs/progress/` kayıtlarında tutulur. Gerçek MySQL kurulumu/testi henüz yapılmadı. Görev sahipleri **TBD**, eşit katkı + her iki üyenin tüm aşamalara katılımı gerekliliği korunacak. Orijinal kaynak dosyalar değiştirilmedi.

## İş akışı ve tanımlar

- `TODO`: başlanmadı; `IN_PROGRESS`: kod/çıktı üzerinde gerçek iş var; `BLOCKED`: somut engel; `DONE`: tamamlanma kriterleri + test/kanıt + progress kaydı var.
- Bağımlılıkları `DONE` olmayan görevler geliştirme için hazır değildir; açık sözleşmeler `TASK-003` ile netleştirilir.
- Her görev PR'ı: `feature/TASK-XXX-short-name`; PR açıklaması `docs/progress/TASK-XXX.md` bağlantısı içerir. Küçük belgeler tek branch'te toplanabilir; görev ID izlenir.
- `TASK-013`–`TASK-017`, özellik geliştirmeden bağımsız büyük ölçüde paralel yürür; veri şemasının sabit/denetlenmiş olması gerekir.
- Son tarih: **3 Aralık 2026, 23:59**. Tarihler hedef penceredir, gerçekte süre ölçülmedi.

## Görevler, bağımlılıklar ve teslim kriterleri

| ID | İş paketi (sorumlu TBD) | Bağımlılık | Kabul/kanıt (özet) | Durum |
|---|---|---|---|---|
| TASK-001 | Kaynak+14 tablo baseline denetimi / gerçek ortam doğrulama | — | 14 tablo/constraint envanteri, DB bağlantı hedefi, riskleri ve çalıştırılabilen izole testleri raporla; onaysız DDL yok | DONE ([ilerleme](progress/TASK-001.md); [PR #1](https://github.com/YunusEmre113/gamehub-bil372/pull/1)) |
| TASK-002 | Repo, minimal Spring Boot/Vite iskeleti, test altyapısı | — | Tek repo, backend+frontend build/smoke ve yapılandırma örnekleri; gerçek sonuçlar progress'te; PR | DONE ([ilerleme](progress/TASK-002.md); [PR #2](https://github.com/YunusEmre113/gamehub-bil372/pull/2) açık) |
| TASK-003 | Ortak sözleşmeleri ve açık finans/oturum kararlarını kesinleştirme; ekip görev sahipliği | TASK-001, TASK-002 | API/DTO, auth/CSRF, money rounding, lock order ve OPEN-01 **onaylı** v1; görev sahipleri belirli | IN_PROGRESS ([öneri](proposals/TASK-003-v1.md), [ilerleme](progress/TASK-003.md); kullanıcı onayı bekleniyor) |
| TASK-004 | Spring Security, auth, izin kontrolleri | TASK-002, TASK-003 | register/login/logout/me, BCrypt, session/CSRF, disabled user/SYSTEM tests | TODO |
| TASK-005 | Güvenli demo başlangıç seed'leri ve wallet/bootstrap | TASK-001, TASK-002, TASK-003 | demo users/admin/SYSTEM, publisher wallet, başlangıç envanter kopyaları; tekrar çalıştırma stratejisi testli | TODO |
| TASK-006 | Wallet primitive, ledger ve finansal transaction çatısı | TASK-003, TASK-005 | kilitli bakiye, 3 hareket, komisyon snapshot, rollback ve BigDecimal testleri | TODO |
| TASK-007 | Katalog, oyun/tür filtreleme, publisher listing ekran/API | TASK-002, TASK-003, TASK-004, TASK-005 | paginated catalog+detail UI/API, ilgili SQL/API testleri | TODO |
| TASK-008 | Oyun satın alma (wallet+license) | TASK-006, TASK-007 | atomic alım, duplicate/yetersiz bakiye, publisher ve SYSTEM credit, negatif test | TODO |
| TASK-009 | Kütüphane, oyun oturumu Oyna/Durdur | TASK-008 | library, süre, açık oturum ve max 8h recovery kuralına uygun testli UI/API | TODO |
| TASK-010 | Envanter ve sabit fiyatlı ilan oluşturma/iptal | TASK-004, TASK-005, TASK-003 | seed item görünür, owner/status, tek ACTIVE listing, UI/API testleri | TODO |
| TASK-011 | Pazaryeri satın alma | TASK-006, TASK-010 | atomic trade, SOLD, owner transfer, 3 ledger, yarış/rollback testleri | TODO |
| TASK-012 | Publisher/admin işlevleri ve komisyon ayarları | TASK-004, TASK-006, TASK-007 | publisher scope, admin account/topup/settings, uygun testli temel ekranlar | TODO |
| TASK-013 | EER, mantıksal şema, 1NF→BCNF analizleri | TASK-001 | EER şekli, ilişki/kısıtlar, tablo bazlı FD ve normal form gerekçesi; ara raporla tutarlı | TODO |
| TASK-014 | MySQL view + GRANT/REVOKE ve yetki kanıtları | TASK-001, TASK-002 | en az anlamlı view(lar), role/privileges, güvenli positive/negative test, rapor örneği | TODO |
| TASK-015 | Python reproducible batch data generator + integrity audit | TASK-001, TASK-005 | seed, 350k sessions hedefi, 250k+ ana işlem verisi, gerçek sayım, FK/ledger audit, batch kanıtı | TODO |
| TASK-016 | 5 gelişmiş analitik SQL + doğrulama | TASK-001, TASK-015 | Q01–Q05, 3+ JOIN ve gelişmiş SQL özellik matrisi, gerçek sonuçların doğrulaması | TODO |
| TASK-017 | Index/EXPLAIN ANALYZE karşılaştırmaları | TASK-015, TASK-016 | paired plans + gerçek tekrar ölçümleri, metodoloji + indeks değerlendirmesi | TODO |
| TASK-018 | Uçtan uca entegrasyon, concurrency ve demo smoke | TASK-008, TASK-009, TASK-011, TASK-012, TASK-014 | P0 test matrisi, API/frontend ve temiz kurulum, açık hatalar net | TODO |
| TASK-019 | Son rapor: DB tasarımı, yöntem, sonuçlar, ekranlar, kaynaklar | TASK-013, TASK-014, TASK-016, TASK-017, TASK-018 | Rehber son rapor başlıkları eksiksiz; gerçek gözlem ve referanslar | TODO |
| TASK-020 | Release/demonstration/teslim doğrulaması | TASK-018, TASK-019 | elektronik kopyalar, demo senaryoları, README kurulum, tarih/teslim kontrolü | TODO |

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
