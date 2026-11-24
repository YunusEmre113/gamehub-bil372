# Ders yönergesine göre gereksinim ve izlenebilirlik matrisi

Asıl kaynak: `sources/Proje_Tanımı (1).docx` (4 sayfalık BİL372 Proje Rehberi). İkincil proje kapsamı: `sources/372ProjeGamehub (1).pdf`; mevcut DDL: `sources/372ProjeGamehub (1).sql`. **Hocanın resmi rehberi ile ara rapordaki proje vaatleri farklı seviyededir.**

| R-ID | Resmi gereksinim / kaynak bölümü | Planlanan kanıt/çıktı | Task | Durum |
|---|---|---|---|---|
| R-01 | Miniworld tanımı, gereksinim analizi (1) | GameHub alan tanımı, rol/senaryo listesi | TASK-019 | Ara raporda var; son rapora işlenecek |
| R-02 | Kavramsal EER, varlık/öznitelik/ilişki/kısıtlar (2) | [Dijital EER + açıklama](academic/TASK-013-eer.md) | TASK-013 | DESIGN_READY; son rapor yerleşimi TASK-019 |
| R-03 | Mantıksal şema, 1NF/2NF/3NF/BCNF (3) | [İlişkisel şema](academic/TASK-013-eer.md) + [14 tablo normalizasyonu](academic/TASK-013-normalization.md) | TASK-013 | DESIGN_READY; son rapor yerleşimi TASK-019 |
| R-04 | Tablolar, PK/FK/UNIQUE/CHECK, referans eylemleri (4) | `database/schema.sql`, DB doğrulama çıktıları | TASK-001 | DDL var, uygulama doğrulanmadı |
| R-05 | İndeksler (4/son rapor) | İndeks envanteri ve performans analizleri | TASK-017 | DDL indeksleri var, ölçüm yok |
| R-06 | MySQL DB rol/yetkisi GRANT/REVOKE (4) | Yetki SQL ve negatif/pozitif erişim kanıtı | TASK-014 | NOT_VERIFIED |
| R-07 | İlk bulk/batch veri yükleme (4) | Tekrarlanabilir Python script + yükleme logu | TASK-015 | NOT_VERIFIED |
| R-08 | Kullanıcı etkileşimli web/desktop/mobile uygulama (5) | React + Spring Boot çalışan demo | TASK-002, TASK-004..TASK-012, TASK-018 | NOT_VERIFIED |
| R-09 | 2/3 katmanlı ve ODBC/JDBC (son rapor) | 3 katman + JdbcTemplate, konfigürasyon | TASK-002, TASK-019 | Tasarım onaylı, kod yok |
| R-10 | BEGIN/COMMIT/ROLLBACK işlemsel bütünlük (5) | `@Transactional` servis, ROLLBACK testleri | TASK-006, TASK-008, TASK-011, TASK-018 | NOT_VERIFIED |
| R-11 | View'lar (son rapor) | View SQL + doğrulama | TASK-014 | NOT_VERIFIED |
| R-12 | Ana işlem tablolarında >=250.000 sentetik satır (not) | Sayım/dağılım, batch kanıtı | TASK-015 | NOT_VERIFIED; yorum belirsiz |
| R-13 | En az 5 non-trivial analitik SQL; >=3 tablo JOIN, subquery ve grouping/window gibi yapılar (not) | 5 ayrı SQL + özellik matrisi + sonuçlar | TASK-016 | VERIFIED (gamehub_synth, 10/10 doğrulama; docs/academic/TASK-016-queries.md) |
| R-14 | Execution Plan ve index etkisi demo + maliyet karşılaştırması (not) | `EXPLAIN ANALYZE`, plan, tekrarlı süre, metodoloji | TASK-017, TASK-020 | NOT_VERIFIED |
| R-15 | Son rapor: problem, gereksinim, EER, mantıksal şema, DB uyarlaması, ortam, view, data, index, query maliyeti, uygulama demo, sonuç, kaynaklar | `docs/delivery.md` kontrol listesine uygun son rapor | TASK-019 | NOT_VERIFIED |
| R-16 | Son rapor + tüm elektronik tasarım/uyarlama/programlama kopyaları; dönem sonu demo | Repo + dokümantasyon + demo paketleme | TASK-020 | NOT_VERIFIED |
| R-17 | 2–3 kişi; eşit katkı ve tüm aşamalara katılım (1) | Dengeli görev sorumluluğu ve inceleme | TASK-003, TASK-020 | Sahiplik henüz atanmadı |

**Tarih:** ara rapor son tarih 20 Ekim 2026 (geçmiş); **son rapor 3 Aralık 2026 23:59**. Demo tarihi yok; teyit edilmeli.

## Ara rapordan çıkan uygulama özellikleri (hocanın birebir teknik dayatması değil)

- Giriş/kayıt, oyun kataloğu ve detay, kütüphane, simüle Oyna/Durdur.
- Tekil envanter, aktif sabit fiyatlı ilan, iptal ve alış, wallet/ledger geçmişi.
- Yayıncı paneli (oyunlar, satış/net gelir), admin paneli (hesaplar, demo topup, komisyonlar), SYSTEM platform cüzdanı.
- Komisyon oranları oyun/pazar için ayrı, başlangıç %30; oyun alımında, pazar ilanı açılırken kilitlenir.
- Gerçek oyun başlatma, gerçek para, açık artırma, takas, arkadaş/sohbet/Workshop, loot sistemi **yok**.

## Teslim kanıtı standardı

R-ID başına **gerçek** çıktı yolu, çalıştırılan komut/test/ölçüm ve varsa ekran görüntüsü/rapor bölümü kaydedilir. DDL'nin tanımlanmış olması test edildiği anlamına gelmez. 250k yorum belirsizse risksiz seçim yapmak ve gerekiyorsa hocadan açıklama almak `docs/risks-and-open-questions.md` içinde takip edilir.
