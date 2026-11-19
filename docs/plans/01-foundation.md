# Uygulama planı P-01 — Baseline, monorepo, sözleşmeler

**Task'lar:** TASK-001, TASK-002, TASK-003, TASK-005 başlangıç kısmı. **Hedef pencere:** 19–22 Kasım 2026 (esnek). Önkoşul: kaynaklar mevcuttur; gerçek MySQL/Java/Node/GitHub ortamı henüz doğrulanmadı.

## Adımlar

1. [TASK-001] `sources/` orijinalleri ve DDL envanterini kontrol et; `database/schema.sql` kaynakla aynı mı sha256 ile doğrula; 14 tablo/PK/FK/CHECK/index raporla.
2. [TASK-001] Çalışılan MySQL sunucusu, DB adı ve izinleri somutlaşmadan DDL çalıştırma. `CREATE DATABASE gamehub; USE gamehub` test DB'sine kayabilir: izole hedef planı çıkar ve şüphede sor.
3. [TASK-002] Mevcut repo varsa Git status/origin/branch; yoksa kullanıcıdan hedef GitHub repo sahipliği/isim bilgisi al. Mevcut geçmişi yeniden başlatma.
4. [TASK-002] Minimal `backend/` Spring Boot (REST, JdbcTemplate, Security için temel bağımlılıklar, JUnit 5), `frontend/` Vite+React, root README komutları, `.gitignore`, secret-free config examples. Henüz business logic yazma.
5. [TASK-002] Gerçek ortamda build/smoke komutlarını çalıştır. Eksik araçlar NOT_RUN; doğru command+output progress'e kaydet.
6. [TASK-003] `docs/interfaces.md` DRAFT sözleşmelerini sun: endpoint, DTO, error, CSRF, JSON para, timezone; OPEN-01/02/03'ü gerekçeli kullanıcı onayıyla çöz. `APPROVED v1` etiketi olmadan büyük paralel özelliğe başlamama.
7. [TASK-003] Ekip üyelerinin tercih/uygunluğuna göre bağımlılıkları dikkate alarak tüm aşamalarda dengeli iş paylaşımını belirle; iki üyenin gerçek katkısını yansıt.
8. [TASK-005] İdempotent ve izole demo seed yaklaşımı tasarla. SYSTEM `login_enabled=false` teknik hesabı ve user wallet, admin, publisher/wallet, seed item copies. Yıkıcı reset yok.

## Kabul

- Schema inspect ve güvenli MySQL hedefi raporu hazır.
- Backend/frontend başlangıcı local build ile doğrulanmış veya neden NOT_RUN açıklanmış; başarılı gösterme.
- Paylaşılan arayüzler + finans/oturum kritik ayrıntıları onaylanmış (TASK-003 DONE için şart).
- DB'yi mevcut verileri bozmayacak biçimde kurma/seed prosedürü mevcut; gerçek SQL çalıştırıldıysa log/kanıt var.
- TASK-001/002/003/005 progress kayıtları ancak gerçek işler yapılınca oluşturulmuş.

## Risk/durdurma

Önceki çalışmanın mevcut repo/DB içinde olduğunu saptarsan koru. Ortamda gerçek veritabanı varsa onu sıfırlama; schema değişikliği, auth/finans model değişikliği, kullanıcının onayı olmadan yapılmaz.
