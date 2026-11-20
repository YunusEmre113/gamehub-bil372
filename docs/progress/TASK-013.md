# TASK-013 — EER, ilişkisel model ve normalizasyon

- **Durum:** DONE — dijital EER, ilişkisel dönüşüm ve 14 tablo analizi hazır; son rapora yerleşim TASK-019'da.
- **Uygulayan / tarih:** Codex (Yunus liderliği), 2026-11-20
- **İlgili plan ve karar:** `docs/plans/04-academic-db.md`; D-01, D-15–D-18; `docs/requirements.md` R-02/R-03
- **Branch / commit / PR:** `feature/TASK-013-eer-normalization`; `d60beab`; [PR #4](https://github.com/YunusEmre113/gamehub-bil372/pull/4).

## Yapılan işler

- 14 tablolu DDL'den kavramsal EER Mermaid çizimi ve açıklamaları oluşturuldu; 20 FK ilişkisi, çokluk/katılım, M:N ilişki varlığı, tür/kopya farkı, wallet XOR, SYSTEM teknik hesabı ve tarihsel satış ele alındı.
- EER'den ilişkisel şemaya 14 tablo eşlemesi, anahtarlar, koşullu UNIQUE, referans eylemleri ve durumlar yazıldı.
- Her tablo için aday anahtar ve temel FD incelendi. Finansal snapshot hesap alanları ile generated virtual sütunlar nedeniyle koşulsuz BCNF iddiasından kaçınıldı.
- Eski mimari/şema inceleme notlarındaki TASK-003 sonrası geçersiz kalan açık oturum ve yuvarlama ifadeleri güncellendi; resmi gereksinim tablosuna çıktılar bağlandı.

## Dokunulan dosyalar ve başlıca semboller

| Yol | İçerik | Neden değişti? |
|---|---|---|
| `docs/academic/TASK-013-eer.md` | `erDiagram`, ilişki ve mantıksal şema tabloları | Dijital EER + dönüşüm |
| `docs/academic/TASK-013-normalization.md` | 14 tablo FD/normal form analizi | Akademik normalizasyon gerekçesi |
| `docs/architecture.md`, `docs/database-review.md` | D-15–D-18 ile uyumlu ifadeler | Eski açık karar metinlerini düzeltme |
| `docs/requirements.md`, `docs/tasks.md` | R-02/R-03 kanıt bağlantısı ve görev durumu | İzlenebilirlik |

## Kabul kriterleri

- [x] Miniworld ve kaynak iş kuralları açıklandı.
- [x] EER görseli: PK, çokluk/katılım, ilişki varlıkları, tür/kopya, wallet XOR ve SYSTEM açıklaması.
- [x] EER→14 ilişkisel tablo, FK/UK ve referans eylemleri eşleştirildi.
- [x] 14 tablo için aday anahtar, FD, 1NF→BCNF değerlendirmesi ve snapshot istisnaları yazıldı.
- [x] Diyagram ve metin dijital Markdown olarak son rapora aktarılabilir durumda.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| Python DDL/diagram/analiz isim ve FK sayımı | PASSED | DDL'deki 14 tablo iki belgede de var; 20 FK ilişkisi diyagramda temsil edildi. |
| `git diff --check` | PASSED | Değişen izlenen belgelerde whitespace hatası yok. |
| PR #4 branch dosyası GitHub Markdown Preview | PASSED | Mermaid `diagram` olarak render edildi; 14 varlık ve 20 ilişki etiketi görünür. |
| MySQL DDL veya uygulama testleri | NOT_RUN | Bu görev yalnız mevcut tasarımın belgesidir; veri/şema ve kod değişmedi. |

## Veri/şema ve güvenlik etkisi

Yok. `database/schema.sql` ve kaynak orijinalleri değiştirilmedi; mevcut DB üzerinde hiçbir işlem yapılmadı. Normalizasyon analizi şema değişikliği önerisi veya onayı değildir.

## Bilinen sorunlar ve devam adımı

- Son raporda (TASK-019) Mermaid görseli uygun çözünürlükte yerleştirilecek; ders raporunun diğer bölümleri bu görev kapsamında tamamlanmadı.
- Uygulamadaki kullanıcı geneli açık oturum, mali ledger eşitliği ve gerçek veri testleri sonraki görevlerin kanıtıdır.
