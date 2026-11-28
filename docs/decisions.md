# Onaylı teknik kararlar ve karar durumu

**Yetki:** Kullanıcı D-01–D-13 üst düzey yaklaşımlarını, TASK-003 kapsamında da v1 sözleşmesinin teknik inceleme sonrası kabulünü onayladı. Bu onay gelecekteki sözleşme, şema veya uygulama değişiklikleri için genel yetki değildir.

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

## TASK-003 kararları — 2026-11-19, ONAYLI

**Onay kapsamı:** Yunus, TASK-003 PR #3'ü Codex'in teknik incelemesinden sonra kabul edip birleştirmeyi yetkilendirdi. Kesin alanlar ve davranışlar `docs/interfaces.md` APPROVED v1'de yer alır. Bunlar yalnız sözleşme kararlarıdır; uygulama kodu veya mevcut DB üzerinde DDL onayı değildir.

| ID | Karar ve gerekçe | Değerlendirilen alternatif | Etki |
|---|---|---|---|
| D-15 | Kullanıcı genelinde tek açık oyun oturumu; başlangıçta kullanıcı satırını kilitle. Ara rapordaki kuralı uygular ve yarışta ikinci oturumu engeller. | Satın alma başına tek açık oturum: mevcut UNIQUE bunu korur ama kullanıcı birden çok oyunda aynı anda açık kalabilir. | TASK-009; `docs/interfaces.md` §1 |
| D-16 | Para `BigDecimal`/iki ondalık; komisyon `HALF_UP`, kalan pay `price−commission`; fiyat ve oran snapshot'ları. Hesap ve ledger tutarlılığını belirler. | `HALF_EVEN` veya payı ayrı yuvarlama: farklı kuruş sonuçları doğurur. | TASK-006/008/011/012; §1–3 |
| D-17 | Oyun alımında oyun→artan wallet ID; pazarda inventory item→listing→artan wallet ID kilidi, kilitten sonra durum tekrar kontrolü. Sabit sıra çakışmaları azaltır. | Listing veya wallet ile başlama: akışlar arasında ters kilit sırası riski. | TASK-006/008/010/011/018; §1, §3 |
| D-18 | REST/DTO, güvenlik, CSRF, hata, para/ID JSON biçimi, UTC zaman ve sayfalama `docs/interfaces.md` APPROVED v1. İstemci ve sunucuya tek sınır verir. | Taslak endpoint ve örtük alanlar: paralel geliştirmede uyumsuzluk yaratır. | TASK-004–012; §2–4 |
| D-19 | İlk görev liderleri Yunus: 004, 007, 008, 009, 012, 013, 016; Murat: 005, 006, 010, 011, 014, 015, 017; 003, 018–020 ortak. Eşit katkı için başlangıç dağılımıdır. | Sahipsiz işler: teslim ve servis çakışması riski. Gerçek katkı ayrıca izlenir. | `docs/tasks.md`; PR/progress kayıtları |
| D-20 | `SYSTEM` teknik hesabı sabit `users.username='SYSTEM'` ile tanınır: `login_enabled=FALSE`, hiçbir parolayla eşleşmeyen hash, e-posta `system@gamehub.local`, tam bir user wallet'ı. Wallet servisleri SYSTEM wallet'ını username üzerinden bulur. Mevcut kimlik kodu (`AuthService`, `CurrentActor`, `SecurityConfig`) bu adı zaten reddeder. **ONAYLI (Murat, 2026-11-24; Yunus incelemesi PR'da).** | `platform_settings.SYSTEM_USER_ID`: ek sözleşme/seed bağımlılığı. | TASK-005, 006, 008, 011 |
| D-21 | TASK-018 Murat payı (2026-11-25, Murat onayı): temiz kurulum + seed tekrarlanabilirliği, pazar/wallet P0 testleri (FIN-05, 06, 07, 08, 09 topup tarafı, 10 pazar tarafı, 11) ve GRANT/REVOKE doğrulaması. Yunus payı: auth, katalog, oyun alımı (FIN-01..04), kütüphane/oturum, publisher/admin. | Ortak görevde sahipsizlik/çakışma. | `docs/tasks.md` TASK-018 |
| D-22 | TASK-019 Murat payı (2026-11-25, Murat onayı): rapor §5 alt bölümleri (view'lar, GRANT/REVOKE, seed/bulk veri ve satır sayıları, indeksler + EXPLAIN ANALYZE) ve §6'da envanter/pazar/wallet demo anlatımı. Yunus: EER, mantıksal şema/BCNF, 5 analitik sorgu, katalog/satın alma/kütüphane anlatımı. Giriş/gereksinim/sonuç/referanslar ortak. | Ortak görevde sahipsizlik. | `docs/tasks.md` TASK-019; `docs/report/` |
| D-23 | Son raporun tamamı (Yunus'a ayrılan §3, §4, analitik sorgu ve katalog/satın alma/kütüphane anlatımı ile ortak bölümler dahil) Murat'ın 2026-11-28 talimatıyla Murat oturumunda yazıldı; D-22 pay bölüşümü yazım için geçersizdir. Yunus içeriği inceleyip onaylayacak/düzeltecek. | Beklemek teslimi riske atıyordu. | `docs/report/final/`; TASK-019 |

## Hâlâ doğrulanması gerekenler

- Bu sözleşmenin uygulaması, gerçek eşzamanlılık, performans, tam rapor ve seed işleri sonraki görevlerdedir; TASK-003 bunların başarı kanıtı değildir.
- Murat'ın özel repoya erişimi henüz yok; daveti kabul ettiğinde PR ve görevleri görebilir. Gerçek iş yükü iki kişinin katkısına göre yeniden değerlendirilebilir.

## Belgelerde değişiklik yönetimi

Yeni karar: ID + tarih + gerekçe + alternatifler + onay durumu + etkilediği görev/sözleşme yolları. Onaysız önemli kararları `PROPOSED` olarak kaydet; görev kodu bunları kesin hüküm saymasın. SQL veya paylaşılan sözleşme değiştiren bir karar, `docs/tasks.md` bağımlılıkları ve ilgili belgeler güncellenmeden uygulanmasın.
