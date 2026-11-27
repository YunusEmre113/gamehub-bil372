# TASK-018 — Entegrasyon, concurrency, demo smoke (Yunus payı)

- **Durum:** DONE (Yunus payı; Murat payı [TASK-018-murat.md](TASK-018-murat.md) ile birlikte görev tamam — merge kullanıcı onayına bağlı)
- **Uygulayan / tarih:** Yunus (Claude Code yardımıyla); 2026-11-27
- **İlgili plan ve karar:** `docs/plans/05-integration-delivery.md` TASK-018 (madde 3: E2E demo); `docs/testing-and-security.md` FIN matrisi
- **Branch / commit / PR:** `feature/TASK-018-integration-yunus`; commit `b1c0cee`; [PR #20](https://github.com/YunusEmre113/gamehub-bil372/pull/20)

## Yapılan işler

- [x] Yunus payındaki FIN maddelerinin testlerle eşlemesi; eksik olan FIN-10 (oyun tarafı) için yeni test.
- [x] Ayrı demo veritabanı `gamehub_demo` (kullanıcı DBeaver'da oluşturup test hesabına yalnız bu şemada yetki verdi; tablo kurulumu kullanıcı onayıyla): `database/schema.sql`'in yalnız DB adı değiştirilmiş kopyası + `database/seed/demo_seed.sql`. İzole test DB'si (`gamehub_task001_test`) bilerek boş tutulduğu için (seed testi de rollback eder) kullanılmadı.
- [x] Gerçek backend (`mvn spring-boot:run`, `gamehub_demo`) + Vite dev sunucusu ile Claude uygulama içi tarayıcısında uçtan uca demo (aşağıdaki tablo).
- [x] Demo sırasında bulunan **2 entegrasyon hatası düzeltildi** (aşağıda), regresyon testi eklendi ve tarayıcıda yeniden doğrulandı.

## FIN eşlemesi (Yunus payı)

| FIN | Kanıt (otomatik test) | Tarayıcı demosunda | Durum |
|---|---|---|---|
| FIN-01 | `GamePurchaseMySqlIntegrationTest.purchaseGrantsLicenceAndPostsThreeLegsWithRateSnapshot`, `differentUsersConcurrentPurchasesBothSucceedAndCreditsAddUp` | Crystal Quest 39.99: bakiye 50.00 → 10.01, kütüphanede, 3 hareket toplamı 0 | PASSED |
| FIN-02 | `insufficientFundsRollsBackPurchaseRowAndLedger` | 0.00 bakiyeyle alım → "Yetersiz bakiye."; satır yok (purchase_id 1 rollback ile boşta kaldı) | PASSED |
| FIN-03 | `secondPurchaseOfSameGameIsRejectedWithoutCharging`, `sameUserConcurrentPurchasesChargeOnlyOnce` | İkinci alım → "Bu oyuna zaten sahipsiniz.", bakiye 10.01 kaldı | PASSED |
| FIN-04 | `failureAfterPostingRollsBackEverything` | — (yapay hata yalnız testte) | PASSED |
| FIN-09 (rol) | `AdminHttpTest.anonymousAndNonAdminAreRejected` | Oyuncu oturumunda `GET /api/admin/users` 403, `POST /api/admin/topups` 403; admin 50.00 yükledi | PASSED |
| FIN-10 (oyun) | **yeni** `rateChangeAffectsOnlyLaterPurchases` | Admin oranı %20 yaptı → Block Drift 9.99 komisyon 2.00; Crystal Quest kaydı %30 / 12.00 olarak kaldı; oran sonra %30'a döndü | PASSED |

## Uçtan uca demo akışı (2026-11-27, `gamehub_demo`)

| Adım | Gözlem | Durum |
|---|---|---|
| Girişsiz katalog | 6 oyun, 5 tür; RPG filtresi → 1 oyun; detayda türler ve "Satın almak için giriş yapın." | PASSED |
| Kayıt → giriş | Yeni hesap oluştu (user + wallet); **ilk girişte hata 1 bulundu**, düzeltmeden sonra temiz | PASSED (düzeltmeyle) |
| Admin | Komisyonları gördü/değiştirdi; demo bakiye 50.00; dave kapat → aç; SYSTEM ve kendi hesabında buton yok | PASSED |
| Oyun alımı / tekrar alım / yetersiz bakiye | FIN-01/02/03 satırları | PASSED |
| Kütüphane | Oyna → **sayfa yenileme sonrası Durdur korunuyor** → Durdur, açık oturum 0 | PASSED |
| Pazar | bob Vanguard Helmet'i 5.00'e listeledi, carol aldı (100.00 → 95.00), eşya carol'da, 3 hareket toplamı 0; **hata 2 burada görüldü** | PASSED (düzeltmeyle) |
| Yayıncı (pixelforge) | İstatistik 2 satış / brüt 49.98 / net 35.98 (27.99 + 7.99, DB ile aynı); yeni oyun eklendi, satıştan kaldırınca herkese açık katalogda 0 sonuç, yayıncı listesinde INACTIVE | PASSED |
| Yetkisiz erişim | Oyuncu → başka yayıncının istatistiği 404 | PASSED |
| Defter tutarlılığı (SQL) | Tüm cüzdanlarda bakiye = hareket toplamı (0 fark); her alım/işlemde 3 bacak, toplam 0 | PASSED |

## Bulunan ve düzeltilen hatalar

1. **Kayıttan sonra giriş başarısız** — `App.jsx` kayıt ve giriş formlarını aynı yerde gösteriyor; React aynı konumdaki kontrolsüz input'ları yeniden kullandığı için kayıt formundaki **e-posta değeri giriş formunun Parola alanında kalıyordu** (gözlem: alan 22 + 15 = 37 karakter). Kayıttan hemen sonra giriş yapan herkes "parola geçersiz" alıyordu. Düzeltme: formlara ayrı `key` (`login` / `register`). Regresyon testi: `App.test.jsx` "kayıttan girişe dönünce e-posta değeri parola alanına taşınmaz" — düzeltme geçici olarak geri alınınca **başarısız**, düzeltmeyle geçiyor.
2. **Önceki kullanıcının katalog mesajı yeni kullanıcıya görünüyor** — çıkış/girişten sonra katalog detayı ve "Satın alındı: 9.99…" mesajı sonraki hesaplara (bob, carol) gösteriliyordu. Düzeltme: `Catalog` bileşeni hesap başına yeniden oluşturuluyor (`key`). Tarayıcıda doğrulandı (carol satın aldı → dave girişinde detay/mesaj yok).

## Dokunulan dosyalar

| Yol | Değişiklik |
|---|---|
| `frontend/src/App.jsx` | Form `key`'leri, `Catalog` hesap `key`'i |
| `frontend/src/App.test.jsx` | Regresyon testi |
| `backend/src/test/java/edu/bil372/gamehub/purchase/GamePurchaseMySqlIntegrationTest.java` | FIN-10 oyun testi |

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `mvn test -B` (`backend/`, izole `gamehub_task001_test`) — 2026-11-27 | PASSED | 122 test, 0 failure/error, 0 skipped (yeni FIN-10 testi dahil) |
| `npm test -- --run` (`frontend/`) | PASSED | 7 dosya, 25 test |
| Regresyon testi düzeltmesiz | FAILED (beklenen) | Hatayı yakaladığını gösterir; düzeltme geri konuldu |
| `npm run build` | PASSED | — |
| `gamehub_demo` kurulumu: şema kopyası + `demo_seed.sql` | PASSED | 14 tablo; users 9, games 6, inventory_items 12, wallets 11 (Murat'ın temiz kurulum sayımlarıyla aynı) |
| Tarayıcı E2E (yukarıdaki tablo) | PASSED | Uygulama içi tarayıcı, `localhost:5173` → `localhost:8080` |

## Veri/şema ve güvenlik etkisi

Uygulama şeması değişmedi. `gamehub_demo` yeni ve ayrı bir demo şemasıdır; `gamehub` ve `gamehub_task001_test`'e yazılmadı. Demo hesapları README'deki yalnız yerel demo parolasını kullanır; demo için oluşturulan test hesabının parolası ve DB hesabının parolası repoya yazılmadı (başlatma betiği repo dışında).

## Bilinen sorunlar ve devam adımı

- Katalog listesi, yayıncı oyun eklediğinde/kaldırdığında kendiliğinden yenilenmiyor (filtre değişince veya sayfa yenilenince güncel). Demo için engel değil.
- `gamehub_demo` içinde demo sırasında oluşan veriler duruyor (deniz_e2e hesabı, 3 oyun alımı, 1 pazar işlemi, "E2E Test Game"). Temiz demo için şema yeniden oluşturulabilir.
- Sonraki: TASK-019 (Yunus bölümleri + birleştirme) ve TASK-020.

## Ek: kayıt/giriş netliği ve arayüz düzeni (2026-11-27, kullanıcı geri bildirimi)

Kullanıcı tarayıcıda kayıt olamadı: alanların görünür etiketi yoktu ve backend'in alan bazlı doğrulama mesajı (`details`, ör. "Parola 8–72 UTF-8 byte olmalı.") ekranda yalnız "Geçersiz kayıt bilgileri." olarak görünüyordu; alınmış ad için de genel CONFLICT metni çıkıyordu.

- `frontend/src/AuthCard.jsx` (yeni): görünür etiketler, ipuçları, backend ile aynı sınırlarla istemci kontrolü, sunucu alan hatalarının ilgili alanın altında gösterilmesi, "Bu kullanıcı adı veya e-posta zaten kullanılıyor.", kayıt sonrası kullanıcı adı girişe taşınır.
- `frontend/src/api.js`: `ApiError.details` korunur ve mesaj olarak kullanılır (tüm ekranlarda daha net hata); sunucu kapalıyken anlaşılır metin.
- `App.jsx` + `styles.css`: üst bar (kullanıcı, Admin/Yayıncı rozeti), cüzdan ve kütüphane yan yana, misafir karşılama + giriş kartı, açık/koyu tema renk değişkenleri. Yeni kütüphane yok.
- Kanıt: `npm test -- --run` 8 dosya / 31 test PASSED (yeni `AuthCard.test.jsx` 6), `npm run build` PASSED; tarayıcıda açık ve koyu temada giriş, kayıt hata gösterimi, yayıncı paneli görsel olarak kontrol edildi.
- Not: backend kullanıcı adında boşluğa izin veriyor (sözleşme yalnız 3–60 karakter diyor); kısıtlamak sözleşme değişikliği olduğundan yapılmadı.
