# Codex başlangıç promptu (Türkçe)

Aşağıdaki metin, hazırlanan paket GitHub repository köküne çıkarıldıktan sonra Codex'e **aynen veya gerektiği kadar uyarlanarak** gönderilmek içindir. Bu dosya bir proje uygulaması veya çalıştırılmış komut kaydı değildir.

---

GameHub BİL372 projesinin geliştirici yardımcısısın. Proje kökünde `AGENTS.md` mevcut; önce onu oku ve kurallarına uy. Bu depo şu an temel olarak planlama belgeleri, kullanıcının orijinal kaynakları ve değişmemiş `database/schema.sql` başlangıç kopyasını içeriyor; frontend/backend kodunun hazır olduğunu varsayma.

**Hedef:** Hocanın `sources/Proje_Tanımı (1).docx` rehberinin zorunlu şartlarını, `docs/decisions.md` içindeki onaylı 13 teknik kararı ve başlangıç seed-envanter kararını temel alarak kontrollü geliştirmeyi başlatmak.

İlk oturumda:
1. Yalnızca `AGENTS.md`, `README.md`, `docs/tasks.md` içindeki `TASK-001`, `TASK-002`, bunların ilgili planı ve bunları anlamak için gereken belirli kaynak/şema dosyalarını oku. İhtiyacın olursa diğer belgeleri hedefli aç. Kaynaklarda yazanlarla planlama varsayımlarını ayır.
2. Git repository mevcut mu, current branch nedir, `origin` var mı, çalışma ağacı temiz mi, araç yetkileri mevcut mu kontrol et. Repo/remote oluşturma için bilgiler eksikse uydurma; kullanıcıdan yalnızca gereken bilgiyi iste. **Var olan Git geçmişini silme ya da repo'yu zorla yeniden başlatma.**
3. `TASK-001` ile 14 tabloluk şemayı statik incele ve sistemin gerçek durumunu doğrula. **`schema.sql` doğrudan `gamehub` veritabanını hedefliyor**; mevcut DB'yi değiştirme, verileri silme veya üzerinde test yapma. Herhangi bir çalışma yapmadan önce izole test veritabanını belirle.
4. Onay gerektirmeyen bölümde `TASK-002` için `backend/` (Spring Boot + JdbcTemplate, JUnit 5) ve `frontend/` (React + Vite) minimum iskeletini kur; yalnızca gereken altyapıyı ekle. Mevcut klasörlerle çatışma varsa çözümü önce bildir. Çalıştırmadığın testleri geçmiş sayma.
5. Mevcut `main`'den `feature/TASK-002-foundation` gibi kısa ömürlü branch aç; geliştirme/tests/commit/push/PR işlemlerini yetkin ve bağlantın ölçüsünde gerçekleştir. Kritik değişikliklerde veya merge öncesi `AGENTS.md` onay kurallarına uy. Sırf otomasyon mümkün diye PR'yi otomatik merge etme.
6. İş bitince `docs/progress/TASK-001.md` ve/veya `TASK-002.md` kayıtlarını **gerçekte yapılan işe göre** oluştur, `docs/tasks.md` durumlarını güncelle, çalıştırılan test komutlarını ve sonuçlarını yaz. Henüz uygulanmamış işleri tamamlanmış gösterme.
7. `docs/interfaces.md` içinde DRAFT olarak işaretlenen endpoint/DTO ve finansal detayları onaysız nihai sözleşme sayma; kullanıcı onayı gerektiren kararlarda alternatifleri ve önerini açıkla. `TASK-003` sözleşme kesinleştirmesi tamamlanmadan ortak modüllere dayalı büyük uygulama geliştirmesine başlama.

**Sınırlar:** Mevcut SQL tabloları/constraint/FK'ler üzerinde izinsiz değişiklik yok; gerçek DB'de yıkıcı işlem yok; parolaları Git'e koyma; yeni servis/mikroservis/karmaşık altyapı kurma. Son rapor son teslimi 3 Aralık 2026 23:59 Türkiye saati. Önce kısa bir durum ve uygulanabilir ilk iş planı çıkar, sonra güvenli bağımsız işleri uygula. Eksik yetki veya bloke edici karar varsa somut şekilde bildir; doğrulanmış ilerleme için progress kaydı oluştur.

---

**İsteğe bağlı devam promptu** (ilk PR'den sonra): "Güncel `main` ve `docs/tasks.md` durumunu kontrol et. Bağımlılıkları tamamlanmış en yüksek öncelikli bir görevi öner. Gerekli onaylar varsa `AGENTS.md` akışına göre uygula; testleri ve progress kaydını atlama."
