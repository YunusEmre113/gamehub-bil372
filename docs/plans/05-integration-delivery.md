# Uygulama planı P-05 — Entegrasyon, rapor ve teslim

**Task'lar:** TASK-018, TASK-019, TASK-020. **Hedef:** 30 Kasım – 3 Aralık 2026. Kritik DB rapor bölümleri daha erken yazılmaya başlanmalı.

## TASK-018 — Integration and acceptance

1. Temiz DB/safe seed kurulumunun gerçekten başka bir ortamda tekrar yapılabildiğini doğrula; veritabanı sıfırlama sadece izole ve açıkça belirlenmiş test hedefinde.
2. Backend unit/API/MySQL integration; frontend seçici test; P0 finans/rollback/parallel test matrisi. Command, sonuç ve blokajları kaydet.
3. E2E demo: register/login -> topup -> game purchase -> library/session -> item listing -> trade -> admin/publisher reporting. Özellikle negatif yetki/çift satış.
4. `docs/testing-and-security.md` test tablosuna göre gerçek kanıtlar; bozuk testleri gizleme. Merge edilen PR'lerde ortak API uyumu tekrar test edilir.

## TASK-019 — Son rapor

1. `docs/delivery.md` hocanın rapor bölüm sırasını izleyerek yaz.
2. EER, relational schema/BCNF, view/role/grant, seed+count, 5 analitik query, EXPLAIN/index tablosu ve ekran görüntülerini **gerçek** çıktılardan ekle.
3. Ara raporla son uygulamanın farkları varsa açık ve teknik gerekçeli biçimde anlat. Verisi olmayan sonucu uydurma.
4. Kod raporla senkron; çalıştırılmayan test/karar belirsizliği varsa dürüstçe sınırlılık yaz.

## TASK-020 — Release checks

1. Teslim saatinden önce son rapor dosyası, elektronik kopyalar, demo ve kaynak kod yeniden kurulabilirlik.
2. Gerçek secret veya büyük synthetic dump Git'te olmamalı; README ve komutlar çalışmalı.
3. Hoca teslim kanalını ve demo gününü doğrula; resmi kaynak demo için gün söylemiyor.
4. Görev/progress ve açık sorunları özetle; yalnız gerçekten biten gereksinimlere tamamlandı de.
5. Kod değişiklikleri PR üzerinden merge, kritik PR'larda kullanıcı onayı. Açık risk varsa raporda belirtilsin.

## Geçiş kriteri

Proje teslimi tamamlanmış sayılmadan önce `TASK-018`, `TASK-019`, `TASK-020` gerçek kanıtlara sahip `DONE` olmalı. Sadece güzel arayüz veya sadece DDL yeterli değildir.
