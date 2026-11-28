# Açık konular, risk kaydı ve onay noktaları

Her madde uygulamaya başlamadan önce gerçekte gerekli olup olmadığına göre değerlendirilir. `RESOLVED` maddelerin sonucu `docs/decisions.md` ve `docs/interfaces.md` içindedir.

| ID | Risk / açık soru | Etki | Öneri / çözüleceği iş | Durum |
|---|---|---|---|---|
| OPEN-01 | Ara raporda kullanıcı başına 1 açık oturum, SQL'de satın alma başına 1 | Oyna/Durdur API ve testleri | Kullanıcı başına tek açık oturum; users satırı kilidi, D-15. Şema değişmez. | RESOLVED 2026-11-19 |
| OPEN-02 | Parasal tutarlarda yuvarlama (iki ondalık) ve komisyon hesap formülü | Yanlış pay, CHECK başarısız | `BigDecimal`, `HALF_UP`, kalan pay; D-16. | RESOLVED 2026-11-19 |
| OPEN-03 | Wallet/listing/item lock sırası ve deadlock stratejisi | Çift satış/yarış, deadlock | Sabit kilit sırası D-17; gerçek yarış testi TASK-018'de. | RESOLVED 2026-11-19 |
| OPEN-04 | MySQL test hedefi; DDL `gamehub` ismine hardcoded | Geliştirme verisi zarar görebilir | TASK-001 izole `gamehub_test` üzerinde 7 PASS/rollback=0 kanıtı; mevcut DB'ye DDL izni yok. | RESOLVED 2026-11-19 |
| OPEN-05 | 250k gereksinimi her ana işlem tablosunda mı toplamda mı? | Değerlendirme riski | TASK-015: birden çok ana işlem tablosunda yüksek hacim; uygunsa hocaya sor | OPEN |
| OPEN-06 | Kesin endpoint/DTO alanları, timezone, CSRF token taşıma | Frontend/backend çakışması | D-18, `docs/interfaces.md` APPROVED v1. | RESOLVED 2026-11-19 |
| OPEN-07 | `SYSTEM` teknik hesabının güvenli başlangıç yöntemi | Komisyon işlemleri çalışmaz | TASK-005: disabled SYSTEM user+wallet; duplicate-safe seed (D-20, `database/seed/demo_seed.sql`) | RESOLVED 2026-11-24 |
| OPEN-08 | Seed/bulk yüklemede finansal ledger eşitliği ve synthetic ownership | Sahte fakat tutarsız demo verisi | TASK-015: invariant query/check ve yükleme sonrası audit | OPEN |
| OPEN-09 | Repo URL, ekip görevlendirmesi, gerçek laptop altyapısı | Codex ilk Git/test işi bloklanabilir | Repo kuruldu, TASK-002 build kanıtı var, başlangıç liderleri D-19; Murat'ın repo daveti henüz kabul edilmedi. | RESOLVED (erişim takibi açık) 2026-11-19 |
| OPEN-10 | Öğretim elemanının demo günü ayrı belirtilmemiş | Planlama / teslim | TASK-020 ile teyit et | OPEN |
| OPEN-11 | Raporun 1NF–BCNF analizi, views, GRANT/REVOKE ve performans kanıtı yok | Dersten eksik teslim | TASK-013..019 akademik iş akışını erkenden sürdür | OPEN |
| OPEN-12 | `database/scripts/synth_setup_root.sql` dosyasının eski bir commit sürümünde gerçek bir yerel DB parolası var (güncel sürüm `CHANGE_ME`). Repo özel; hesaplar yalnız `localhost`. | Geçmişe erişen biri parolayı görebilir; aynı parola başka hesapta kullanıldıysa o da etkilenir | Parolayı değiştir; teslimi `git archive` ile paketle. Geçmiş yeniden yazımı (force-push) ekip onayı olmadan yapılmaz. | OPEN 2026-11-28 |

## Öncelikli teknik risk mitigasyonları

1. Finansal tutarlılık: immutable sale snapshots + balance/ledger alignment + rollback + duplicate/parallel tests.
2. Güvenlik: session identity, server-side ownership/admin, SYSTEM login disabled; CSRF/CORS doğrulama.
3. Data generator: deterministik seed, FK sırasıyla bulk yükleme; 250k+ satır, arayüzde tam tabloyu çekmemek.
4. Süre: hoca şartları ve son rapor, kozmetik frontend'den önce; basit uygulama/akademik kanıtları paralel yürüt.
5. Git entegrasyonu: feature PR'leri; shared contract/SQL/auth değişikliklerinde kullanıcı onayı ve test.

Her OPEN kararı, seçilen sonuç ve onay tarihiyle `docs/decisions.md` veya bu dosyadaki "Resolved" tablosuna geçirilir. Yalnızca raporlama amacıyla açık maddeler kesinleşmiş sayılmaz.
