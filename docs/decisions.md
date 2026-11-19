# Onaylı teknik kararlar ve karar durumu

**Yetki:** Kullanıcı, aşağıdaki 13 üst düzey yaklaşımı sırayla onayladı; bu onaylar varsayımsal endpoint isimleri, dosya yapısının tüm ayrıntıları veya gerçek uygulama/tasarım değişiklikleri için genel onay sayılmaz.

| ID | Onaylanan karar | Çıktı / sınır |
|---|---|---|
| D-01 | 14 tabloluk mevcut MySQL şeması temel alınır; yalnız gerekli düzeltmeler | Değişiklik onaya tabi; SQL sıfırdan tasarlanmaz |
| D-02 | React+Vite → Spring Boot REST (controller/service/repository) → JdbcTemplate → MySQL 8.x/InnoDB | JPA/Hibernate yok; 3 katman |
| D-03 | Service `@Transactional`, kritik satırlar `SELECT ... FOR UPDATE`, `BigDecimal` | Atomic işlemler, rollback, kilit tutarlılığı |
| D-04 | Spring Security session+HttpOnly cookie, BCrypt; app yetkisi ve DB GRANT/REVOKE ayrı | SYSTEM giriş yapamaz, CSRF korunur |
| D-05 | REST/JSON/DTO, standart hatalar, sayfalama ve ortak sözleşmeler | Kesin endpoint/alanlar ayrıca netleştirilecek |
| D-06 | Tek uygulamada işlev bazlı modüller; uçtan uca, dengeli görev paylaşımı | Ortak servisleri tek sahiplik/sözleşmeyle koru |
| D-07 | Tek repository, `frontend/`, `backend/`, `database/`, `docs/`; backend feature-based | Gereksiz klasör / servis oluşturma |
| D-08 | Referans `schema.sql` + gerekirse numaralı SQL migration | Flyway/Liquibase varsayılan değil, DDL ön-onay |
| D-09 | Python sabit seed + batch insert sentetik veri; EXPLAIN ANALYZE kıyasları | ~350.000 sessions hedefi; ölçümler gerçek olmalı |
| D-10 | JUnit5/Mockito + gerçek izole MySQL integration + seçici React testleri | Kritik finansal/veri bütünlüğü öncelikli |
| D-11 | `main → feature branch → PR → main`, dev yok | Codex Git otomasyonu, riskli merge onayı |
| D-12 | AGENTS merkezli görev/izin/test/progress kuralları | Az bağlam okuma, dürüst test raporu |
| D-13 | Ortak altyapı, sonra bağımlılıklara göre uçtan uca teslim; DB raporlama paralel | 3 Aralık teslim, zorunlu ders çıktıları öncelikli |

**D-14 (ilave iş kuralı, ONAYLI):** Oyuncuların ilk tekil envanter eşyaları **seed/demo verisiyle** oluşturulur; oyundan loot/drop/ödül kazanma sistemi kapsam dışıdır. Pazaryerinde eşyanın el değiştirmesi uygulama transaction'ıyla gerçekleşir.

## Onaylanmamış ayrıntıları yanlış okumama

- Oyun oturumunda kullanıcı genelinde tek açık oturum mu, satın alma başına tek açık oturum mu? Kaynaklar farklı; `docs/risks-and-open-questions.md` içinde açık.
- Satış fiyatı/komisyon yuvarlama (`BigDecimal` scale/rounding), hesap kilidi ve tam API DTO/endpoint sözleşmeleri **henüz kesinleştirilmedi**. `TASK-003` sonrası ilgili önemli kararlar onaylanmalı.
- Görev sahipleri ve GitHub repository URL'si bilinmiyor; uydurma.
- Test, benchmark, uygulama ve rapor **henüz hazır değil**. Önceden hazırlanmış SQL/ara rapor tamamlanmış çalışan yazılım değildir.

## Belgelerde değişiklik yönetimi

Yeni karar: ID + tarih + gerekçe + alternatifler + onay durumu + etkilediği görev/sözleşme yolları. Onaysız önemli kararları `PROPOSED` olarak kaydet; görev kodu bunları kesin hüküm saymasın. SQL veya paylaşılan sözleşme değiştiren bir karar, `docs/tasks.md` bağımlılıkları ve ilgili belgeler güncellenmeden uygulanmasın.
