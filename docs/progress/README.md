# Progress kayıtları

Bu dizin **gerçek yapılmış işlerin kanıt defteridir**; başlangıçta tamamlanmış görev bulunmaz. Yalnız `TEMPLATE.md` burada hazırdır.

Her görev gerçekte yürütüldüğünde `TASK-XXX.md` oluştur:

- Görev ID, durum, tarih, uygulayan, bağlı karar/sözleşme.
- Tamamlanan/eksik kabul kriterleri, somut dosya-sınıf-fonksiyon referansları.
- Çalıştırılan komut ve test sonucunu `PASSED`, `FAILED`, `NOT_RUN` olarak ayrı ayrı kaydet.
- DB/schema/migration etkisi, onay bilgisi, branch/commit/PR (varsa gerçek referans).
- Açık blokajlar, sonraki adım, etkilediği diğer görevler.

Task başarı kriteri ve zorunlu test tamamlanmadıysa `docs/tasks.md` satırına `DONE` yazma. Boş/dummy kayıt üretme. Progress'e kaynak/secret/veri dump'ı yapıştırma.
