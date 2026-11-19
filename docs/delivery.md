# Final rapor, demo ve teslim kontrolü

**Resmi tarih:** 3 Aralık 2026, 23:59 Türkiye saati. Ara rapor 20 Ekim 2026'da teslim edilmesi gereken ayrı çıktıydı. **Demo günü resmi kaynaklarda yok**; teyit et.

## Son rapor iskeleti (resmi rehberin sırasını koru)

- [ ] 1. Gerçek dünya probleminin tanımı (GameHub miniworld; kapsam/aktörler).
- [ ] 2. Gereksinim analizi (fonksiyonel, iş kuralları, kapsam dışı).
- [ ] 3. Kavramsal tasarım: EER diyagramları, varlıklar, ilişkiler, cardinality/participation.
- [ ] 4. Mantıksal tasarım: ilişkisel şema, PK/FK, 1NF–BCNF ve işlevsel bağımlılıklar.
- [ ] 5. Tasarım uyarlaması: yazılım/donanım/DBMS ortamı ve JDBC katmanları; CREATE TABLE ve constraint açıklaması.
- [ ] 5. altı: view'lar, GRANT/REVOKE, seed/bulk veri yükleme ve gerçek satır sayısı.
- [ ] 5. altı: indeksler, en az 5 advanced SQL, sorgu maliyetleri, EXPLAIN/EXPLAIN ANALYZE kıyasları.
- [ ] 6. Uygulama program tanıtımı ve örnek kullanım: rol, ekran, login, satın alma, market transferi, wallet ve session demo.
- [ ] 7. Sonuç: başarılar, kısıtlar, doğrulanmış bulgular.
- [ ] 8. Referanslar: ders rehberi, gerekirse teknoloji dokümanları ve kullanılan dış kaynaklar.

## Demo senaryoları (öneri)

1. Seed edilmiş user/admin/publisher ile giriş; kullanıcı kataloğunda filtre ve game detail.
2. Admin demo topup; kullanıcı wallet geçmişi.
3. Oyun satın alma: oyuncu -100, publisher +70, SYSTEM +30 **yalnız fiyat/komisyon %30 örneği için**; 3 ledger, kütüphane, aynı oyunu ikinci kez reddetme.
4. Oyna/Durdur, süre; stale 8h recovery (policy onayı sonrası).
5. Seed item: seller listeler; başka user satın alır; listing SOLD, yeni owner, üç ledger; kendi ilanı alınamaz.
6. Publisher ve admin yetkileri; normal user admin endpoint'ine erişemez.
7. En az 250.000 sentetik ana işlem verisini sayım göster; en az 5 analitik SQL; indeksli/indekssiz `EXPLAIN ANALYZE` karşılaştırması; MySQL rol/grant test örneği.

## Elektronik teslim paketi kontrolü

- [ ] Çalışan `backend/` ve `frontend/` kaynakları + bağımlılık tanımları.
- [ ] `database/schema.sql`, yalnız onaylı migration'lar, seed script, bulk generator, analitik SQL ve plan ölçüm sonuçları.
- [ ] EER görseli/şema, normalizasyon ve son rapor PDF/DOCX (hocanın teslim biçimine göre).
- [ ] README: önkoşullar, güvenli DB kurulumu, güvenlik örnekleri, test komutları, demo hesap yöntemleri.
- [ ] Test raporu: gerçek PASSED/FAILED/NOT_RUN, concurrency ve rollback kanıtı, açık sorunlar.
- [ ] Uygulama demo senaryosu uçtan uca denendi.
- [ ] Secret'lar ve büyük dump'lar Git'te yok; boş ortamdan kurulabilirlik denendi.
- [ ] Ekip katkısı ve belge/uygulama aşamaları dengeli ve doğru temsil edildi.
- [ ] Teslim platformu, son dakika ve demo günü doğrulandı; 3 Aralık 23:59'u geçmedi.

**Bu dosya bir kontrol listesidir, tamamlanmış kanıt değildir.** Uygulamanın ve raporun bitmiş olduğuna ilişkin işaretler, gerçekten tamamlanıp gözlemlenmeden işaretlenmemelidir.
