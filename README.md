# GameHub — BİL372 geliştirme planı

Bu arşiv, **kodlanmış/çalışan bir GameHub teslimi değil**, mevcut ara rapor ve 14 tabloluk SQL tasarımını esas alan, Codex destekli **geliştirme ve teslim planıdır**. Hazırlanma tarihi: **19 Kasım 2026**. Son rapor son teslim: **3 Aralık 2026, 23:59 (Türkiye saati)**. Demo günü kaynaklarda belirtilmiyor.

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
| `docs/decisions.md` | Onaylanan 13 karar + demo seed kararı |
| `docs/architecture.md` | Katmanlar, modüller, veri/transaction ilkeleri |
| `docs/interfaces.md` | API/servis sözleşmesi taslakları ve sözleşme kilitleme süreci |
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

- **ONAYLI:** 13 üst düzey teknik karar ve envanter eşyalarının başlangıçta seed/demo ile verilmesi.
- **TASLAK:** Örnek endpoint/DTO alanları, kesin SQL sorguları, Java package isimleri, kişilere görev atanması; bu belgelerde öneri olarak verilir. Önemli ortak sözleşmeler uygulanmadan önce netleştirilmeli.
- **DOĞRULANMADI:** Çalışan frontend/backend, gerçek MySQL importu, eşzamanlılık ve performans sonuçları, tamamlanmış EER/normalizasyon, son rapor. Kod/çalıştırılmış test varmış gibi davranma.

## Kapsam

Oyun mağazası, sanal bakiye ile oyun lisansı, oynama oturumu simülasyonu, envanter, sabit fiyatlı pazaryeri, yayıncı/admin fonksiyonları ve DB analitiği. Kapsam dışı: gerçek oyun çalıştırma/indirme, gerçek ödeme/para çekme, açık artırma, kullanıcılar arası takas, arkadaş/sohbet, Workshop, loot sistemi.

Ekip: iki üye. Kimin hangi görevleri üstleneceği henüz **atanmadı**; hoca eşit katkı ve tüm aşamalara katılım istiyor. Git varsayılanı `main → feature/* → PR → main`, ayrı `dev` yok.

## Yerel geliştirme başlangıcı

### TASK-002 iskelet komutları

- Java 21 ve Maven 3.9+: `cd backend` ardından `mvn test` veya `mvn spring-boot:run`.
- Node 24 ve npm 11: `cd frontend`, `npm ci`, `npm test`, `npm run build`, `npm run dev`.
- Backend çalıştırmadan önce `.env.example` içindeki **yer tutucu** değerleri gerçek izole geliştirme veritabanına göre ortam değişkeni olarak tanımlayın. Dosyayı olduğu gibi kullanmayın; kaynak şemasını otomatik yükleme kapalıdır.
- Henüz API, kimlik doğrulama akışı veya işlev kodu yoktur. Frontend ekranı yalnız ortam smoke kontrolüdür.


Başlangıç arşivinde uygulama kodu yoktu; `TASK-002` ile minimum `backend/` ve `frontend/` iskeleti eklendi. `database/schema.sql` orijinal olarak `gamehub` veritabanını oluşturur ve `USE gamehub` içerir; **test veritabanında doğrudan çalıştırma, yanlış DB'yi değiştirebilir.** Geliştirme/test ortamı netleştirilmeden veya kullanıcı onayı olmadan mevcut DB'ye şema yüklenmemelidir. `docs/plans/01-foundation.md` güvenli başlangıç sırasını tarif eder.

Hiçbir benchmark süresi, test sonucu ya da işin tamamlandığı iddia edilmez. Progress ve görev durumları gerçek geliştirme sırasında güncellenir.
