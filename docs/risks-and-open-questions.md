# Açık konular, risk kaydı ve onay noktaları

Her madde uygulamaya başlamadan önce gerçekte gerekli olup olmadığına göre değerlendirilir. Bunlar **karar verilmiş varsayımlar değildir**.

| ID | Risk / açık soru | Etki | Öneri / çözüleceği iş | Durum |
|---|---|---|---|---|
| OPEN-01 | Ara raporda kullanıcı başına 1 açık oturum, SQL'de satın alma başına 1 | Oyna/Durdur API ve testleri | TASK-003'te kullanıcıya net tercihi sor; schema'yı onaysız değiştirme | OPEN |
| OPEN-02 | Parasal tutarlarda yuvarlama (iki ondalık) ve komisyon hesap formülü | Yanlış pay, CHECK başarısız | `BigDecimal` ile deterministik politika öner; TASK-003 kullanıcı onayı | OPEN |
| OPEN-03 | Wallet/listing/item lock sırası ve deadlock stratejisi | Çift satış/yarış, deadlock | TASK-003 ortak lock order; TASK-018 gerçek eşzamanlı test | OPEN |
| OPEN-04 | MySQL test hedefi; DDL `gamehub` ismine hardcoded | Geliştirme verisi zarar görebilir | İsim/bağlantı doğrulama; TASK-001; izinsiz import yok | OPEN |
| OPEN-05 | 250k gereksinimi her ana işlem tablosunda mı toplamda mı? | Değerlendirme riski | TASK-015: birden çok ana işlem tablosunda yüksek hacim; uygunsa hocaya sor | OPEN |
| OPEN-06 | Kesin endpoint/DTO alanları, timezone, CSRF token taşıma | Frontend/backend çakışması | TASK-003 ile `docs/interfaces.md` v1 onayı | OPEN |
| OPEN-07 | `SYSTEM` teknik hesabının güvenli başlangıç yöntemi | Komisyon işlemleri çalışmaz | TASK-005: disabled SYSTEM user+wallet; duplicate-safe seed | OPEN |
| OPEN-08 | Seed/bulk yüklemede finansal ledger eşitliği ve synthetic ownership | Sahte fakat tutarsız demo verisi | TASK-015: invariant query/check ve yükleme sonrası audit | OPEN |
| OPEN-09 | Repo URL, ekip görevlendirmesi, gerçek laptop altyapısı | Codex ilk Git/test işi bloklanabilir | TASK-002/003: gerçek mevcut durumu tespit et, uydurma | OPEN |
| OPEN-10 | Öğretim elemanının demo günü ayrı belirtilmemiş | Planlama / teslim | TASK-020 ile teyit et | OPEN |
| OPEN-11 | Raporun 1NF–BCNF analizi, views, GRANT/REVOKE ve performans kanıtı yok | Dersten eksik teslim | TASK-013..019 akademik iş akışını erkenden sürdür | OPEN |

## Öncelikli teknik risk mitigasyonları

1. Finansal tutarlılık: immutable sale snapshots + balance/ledger alignment + rollback + duplicate/parallel tests.
2. Güvenlik: session identity, server-side ownership/admin, SYSTEM login disabled; CSRF/CORS doğrulama.
3. Data generator: deterministik seed, FK sırasıyla bulk yükleme; 250k+ satır, arayüzde tam tabloyu çekmemek.
4. Süre: hoca şartları ve son rapor, kozmetik frontend'den önce; basit uygulama/akademik kanıtları paralel yürüt.
5. Git entegrasyonu: feature PR'leri; shared contract/SQL/auth değişikliklerinde kullanıcı onayı ve test.

Her OPEN kararı, seçilen sonuç ve onay tarihiyle `docs/decisions.md` veya bu dosyadaki "Resolved" tablosuna geçirilir. Yalnızca raporlama amacıyla açık maddeler kesinleşmiş sayılmaz.
