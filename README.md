# GameHub — BİL372 projesi

Repo, mevcut ara rapor ve 14 tabloluk SQL tasarımını esas alan geliştirme çalışmasıdır; tamamlanmış ürün değildir. Son rapor son teslim: **3 Aralık 2026, 23:59 (Türkiye saati)**. Demo günü kaynaklarda belirtilmiyor. Gerçek görev durumları `docs/tasks.md` içindedir.

## Nereden başlamalı?

1. Bu dosyayı ve `sources/README.md` dosyasını incele; hocanın şartlarında `sources/Proje_Tanımı (1).docx` **asıl yetkili kaynaktır**.
2. Kod yazan AI önce `AGENTS.md`, sonra atanmış görev satırını `docs/tasks.md` içinden ve gerekli mimari/sözleşme bölümlerini okumalı.
3. **Önce** `docs/decisions.md` ve `docs/risks-and-open-questions.md` içindeki açık kararları gözden geçir. Onay gerektiren konuyu kesinleştirme.
4. Başlangıç için `CODEX_START_TR.md` içindeki Türkçe promptu Codex'e ver.

## Belgeler

| Yol | İşlev |
|---|---|
| `AGENTS.md` | Codex çalışma, izin, Git, test, progress talimatları |
| `CODEX_START_TR.md` | İlk Codex oturumu için Türkçe prompt |
| `docs/requirements.md` | Hoca şartları → görev/kanıt eşlemesi |
| `docs/decisions.md` | Onaylı teknik ve iş kararları |
| `docs/architecture.md` | Katmanlar, modüller, veri/transaction ilkeleri |
| `docs/interfaces.md` | APPROVED v1 API/DTO ve servis sözleşmesi |
| `docs/database-review.md` | Mevcut 14 tablonun değerlendirilmesi ve doğrulama noktaları |
| `docs/data-and-performance.md` | Sentetik veri, analitik SQL, benchmark planı |
| `docs/testing-and-security.md` | Test matrisi, auth, MySQL GRANT/REVOKE |
| `docs/tasks.md` | Görev ID'leri, bağımlılıklar, bitiş koşulları ve durumlar |
| `docs/plans/` | Aşama bazlı uygulanabilir iş planları |
| `docs/progress/` | Task bazlı kısa kanıt/kayıt şablonu |
| `docs/delivery.md` | Son rapor, demo ve teslim kontrol listesi |
| `database/schema.sql` | **Orijinal SQL'in değiştirilmemiş başlangıç kopyası** |
| `sources/` | Yüklenen üç dosyanın orijinalleri + kaynak manifestosu |

## Onay, gerçek durum ve risk ayrımı

- **ONAYLI:** `docs/decisions.md` kararları ve `docs/interfaces.md` v1 sözleşmesi.
- **YAPILDI:** İskelet build/smoke, izole MySQL şema kontrolleri ve TASK-013 dijital EER/normalizasyon belgeleri; gerçek kanıtlar ilgili progress kayıtlarında.
- **DOĞRULANMADI:** Uçtan uca çalışan ürün, finansal eşzamanlılık/performans sonuçları ve son rapor. Her görev kendi test durumunu bildirir.

## Kapsam

Oyun mağazası, sanal bakiye ile oyun lisansı, oynama oturumu simülasyonu, envanter, sabit fiyatlı pazaryeri, yayıncı/admin fonksiyonları ve DB analitiği. Kapsam dışı: gerçek oyun çalıştırma/indirme, gerçek ödeme/para çekme, açık artırma, kullanıcılar arası takas, arkadaş/sohbet, Workshop, loot sistemi.

Ekip: iki üye. İlk görev liderleri `docs/tasks.md` içinde; hoca eşit katkı ve tüm aşamalara katılım istiyor. Git varsayılanı `main → feature/* → PR → main`, ayrı `dev` yok.

## Yerel geliştirme başlangıcı

### TASK-002 iskelet komutları

- Java 21 ve Maven 3.9+: `cd backend` ardından `mvn test` veya `mvn spring-boot:run`.
- Node 24 ve npm 11: `cd frontend`, `npm ci`, `npm test`, `npm run build`, `npm run dev`.
- Backend çalıştırmadan önce `.env.example` içindeki **yer tutucu** değerleri gerçek izole geliştirme veritabanına göre ortam değişkeni olarak tanımlayın. Dosyayı olduğu gibi kullanmayın; kaynak şemasını otomatik yükleme kapalıdır.
- HTTPS ortamında `GAMEHUB_COOKIE_SECURE=true` ayarlayın; yerel HTTP geliştirmede `false` kullanılabilir. Session cookie `HttpOnly` ve `SameSite=Lax` olarak ayarlanır.
- TASK-004 auth API'si geliştirme aşamasındadır; frontend ekranı hâlâ ortam smoke kontrolüdür.

Başlangıç arşivinde uygulama kodu yoktu; `TASK-002` ile minimum `backend/` ve `frontend/` iskeleti eklendi. `database/schema.sql` orijinal olarak `gamehub` veritabanını oluşturur ve `USE gamehub` içerir; **test veritabanında doğrudan çalıştırma, yanlış DB'yi değiştirebilir.** Geliştirme/test ortamı netleştirilmeden veya kullanıcı onayı olmadan mevcut DB'ye şema yüklenmemelidir. `docs/plans/01-foundation.md` güvenli başlangıç sırasını tarif eder.

### TASK-005 demo seed

`database/seed/demo_seed.sql` idempotent ve yıkıcı olmayan demo verisini yükler (SYSTEM, admin, 5 oyuncu, 2 yayıncı + wallet'lar, türler, oyunlar, eşya tipleri, tekil envanter kopyaları, oyunculara 100.00 DEMO_TOPUP). Dosya `USE` içermez; hedef veritabanını siz seçersiniz ve tekrar çalıştırmak satır sayısını değiştirmez:

`mysql -u <kullanıcı> -p <hedef_veritabanı> < database/seed/demo_seed.sql`

- **Yalnız yerel demo parolası:** tüm demo hesapların (`admin`, `alice`, `bob`, `carol`, `dave`, `erin`, `pixelforge`, `nebulagames`) parolası `GameHubDemo!2026`'dır. Gerçek ortamda kullanmayın. Repoda yalnız BCrypt hash'i vardır.
- `SYSTEM` hesabı giriş yapamaz (`login_enabled=FALSE`); komisyon wallet'ı olarak kullanılır (D-20).

Benchmark henüz yoktur. İzole MySQL şema kontrolü ve çalıştırılan testler `docs/progress/` içinde kayıtlıdır.
