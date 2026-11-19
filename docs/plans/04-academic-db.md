# Uygulama planı P-04 — Dersin veritabanı çıktıları

**Task'lar:** TASK-013, TASK-014, TASK-015, TASK-016, TASK-017. **Hedef:** 19–30 Kasım (paralel, esnek). Bu çalışmayı frontend sona erince başlatma.

## TASK-013 — EER, ilişkisel model ve normalizasyon

1. Miniworld aktörleri/varlıkları/ilişkileri ve business rule'ları kaynaklarla eşleştir.
2. Gerçek kavramsal EER çiz: PK, cardinality, participation, associative entities, item type vs item copy, ownership, wallet XOR, system account.
3. EER → relational schema karşılıklarını göster; referans eylemleri ve satır durumlarını açıkla.
4. 14 tablonun her biri için candidate key ve işlevsel bağımlılıkları yaz; 1NF, 2NF, 3NF, BCNF gerekçesi. Snapshot alanları gibi tarihsel kayıtları ele al, otomatik "hepsi BCNF" deme.
5. Görsel + açıklama son rapora hazır; dosya/çizim formatı görev yürütümünde seçilsin.

## TASK-014 — View'lar ve DB rolleri

1. Kullanışlı 1–3 view öner (ör. game sales summary veya pazar geçmişi); kapsamı gerçek sorgulara göre seç.
2. MySQL kullanıcı/rol yetkilerini `GRANT/REVOKE` ile **izole DB** üzerinde göster. App hesabı ve readonly raporlama rolünü ayrı düşün.
3. Pozitif/negatif yetki denemelerini gerçekten yürüt; admin/root credentials dokümana koyma.
4. View oluşturma ve rol yetki SQL dosyalarını `database/` altında gerçek görev sırasında üret.

## TASK-015 — Bulk synthetic data

1. `docs/data-and-performance.md` veri hacmi hedefleri ve OPEN-05 belirsizliği.
2. Python seed + batch size; önce küçük smoke ve invariant kontrol, sonra büyük dataset.
3. ~350k game sessions ve birden çok ana işlem tablosu yüksek hacimde. En az 250k koşulunu karşıladığı kanıtlanacak; ledger satırları ve finansal mutabakat doğru.
4. Çalıştırma süresi/satır sayısı/seed/MySQL sürümü ve bütünlük raporu; büyük dump Git'e eklenmez.

## TASK-016 — 5 analitik sorgu

1. `Q01..Q05` tasarımlarını SQL olarak yaz; her biri gerçekten üç veya daha fazla tablo JOIN içersin.
2. Subquery, GROUP BY/HAVING ve window özelliklerini matriste göster. Duplicate-join ile gelir iki kez sayılmasın.
3. Gerçek veri üzerinde sonuçların iş kuralıyla uyumunu küçük golden fixture veya çapraz SQL ile kontrol et.

## TASK-017 — Index comparison

1. Her sorgunun plain baseline ve uygun indeks planını tespit et. Mevcut indeksleri izinsiz silme.
2. `EXPLAIN ANALYZE` ve gerekirse optimizer hints kullanarak erişim yolu değişimini ispatla.
3. Aynı veri/parametre ve çoklu ölçüm; rows, execution time, plan, sıcak/soğuk cache etkisi; başarısız hızlanmayı da açıkça raporla.
4. Son rapora grafik/tablo ve metodoloji; üretilmeyen deney verisini uydurma.

## Akademik bitiş kriteri

Resmi `docs/requirements.md` R-02/03/05/06/07/11/12/13/14 maddelerinin her birinin **kanıt dosyası ve gerçek sonuç** bağlantısı var. Test ve ölçüm başarısı kanıtlanmadan DONE değil.
