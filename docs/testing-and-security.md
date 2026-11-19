# Test ve güvenlik stratejisi

## 1. Test araçları (onaylı)

- Backend: JUnit 5 + Mockito unit, Spring Boot Test/MockMvc API, **gerçek ve izole MySQL 8.x** repository + transaction integration tests.
- Frontend: Vitest + React Testing Library, **seçici** iş akışı/buton/hata testi.
- DB/performance: SQL invariant check ve `EXPLAIN ANALYZE`, tekrarlı indeks ölçümü.
- Demo: manuel uçtan uca senaryo, ekran ve rapor ile desteklenmiş.
- H2, MySQL davranışının yerine geçen tek integration DB olarak kullanılmaz. Testcontainers opsiyoneldir; Docker zorunluluğu yaratma.

## 2. P0 test matrisi: para ve eşzamanlılık

| ID | Senaryo | Beklenen |
|---|---|---|
| FIN-01 | Yeterli bakiyeyle oyun alımı | 1 purchase + 3 ledger + buyer debit + publisher credit + SYSTEM credit; toplam dengeli |
| FIN-02 | Yetersiz bakiye | hata, hiçbir kısmi bakiye/ledger/license değişimi yok |
| FIN-03 | Aynı kullanıcı aynı oyunu ikinci kez alır | UNIQUE/servis çatışması; ek ücret yok |
| FIN-04 | Oyun satın alma ortasında yapay istisna | tam rollback |
| FIN-05 | İki alıcı aynı aktif market listing'i yarışarak alır | yalnız 1 trade, 1 owner transfer, 1 finansal hareket üçlüsü |
| FIN-06 | Satıcı kendi ilanını alır | engel, finansal etki yok |
| FIN-07 | Başkasının eşyası listelenir / iptal edilir | 403/409 uygun sözleşme, etki yok |
| FIN-08 | Pazar satın alma ortasında hata | eski owner/listing/balance/ledger aynı kalır |
| FIN-09 | Demo topup yalnız admin | admin pozitif topup ve ledger; normal kullanıcı reddedilir |
| FIN-10 | Değişen komisyon oranı geçmiş trade/purchase'ı etkilemez | snapshot sabit; yeni transaction güncel oran kullanır |
| FIN-11 | İki farklı wallet üzerindeki çakışan işlemler | deadlock/çakışma güvenli davranış; sessiz çift debit yok |

## 3. P1 API / auth / işlevler

- Kayıt ile hesap+wallet atomik oluşur; duplicate username/email 409 veya belirlenmiş hata.
- BCrypt hash saklanır; yanıt hash içermez; login/logout/session geçerliliği, `login_enabled=false`, SYSTEM giriş reddi.
- CSRF olmadan unsafe request engeli; React dev origin credential davranışı; CORS wildcard+credentials gibi tehlikeli kombinasyon yok.
- Yayıncı yalnız sahip olduğu publisher/games için write veya rapor erişir.
- Admin-only hesap/komisyon/topup endpointleri erişim kontrolü.
- Oyun listeleme/filter/pagination; kütüphane yalnız sahip olunan oyunlar; oturum start/stop/duration ve 8h stale logic (nihai iş kuralına göre).
- Kullanıcı kendi envanterini listeler; yalnız sahibi ilan açar/iptal eder; SOLD ilan yeniden alınamaz.
- `400/401/403/404/409` hata gövdelerinin sözleşmesi.

## 4. P2 akademik / veri / performans

- SQL baseline 14 tablo, CHECK/UNIQUE/FK ve referans eylemleri.
- MySQL rollerinin least-privilege olumlu/olumsuz sorguları (GRANT/REVOKE gerçekten uygulandı mı?).
- En az 5 Q sorgusu syntax+sonuç+3+ JOIN matrisi.
- Seed data invariants, row count 250k gereksinimi ve batch yükleme kanıtı.
- İndeks plan farkları ve ölçüm; koşular kaydedildi, hızlanma varsayılmıyor.

## 5. Ortam güvenliği

- Spring Security session cookie HttpOnly; HTTPS'de Secure; SameSite, CORS ve CSRF dev/prod farkı test edilecek. `XSRF-TOKEN` gibi client-readable CSRF token seçimi **tek tek netleştirilecek**; session cookie HttpOnly kalmalı.
- En az yetkili MySQL app account, ayrı readonly/report role örneği, admin/DDL kurulum hesapları ayrı. `GRANT/REVOKE` scriptleri yalnız kontrollü DB test ortamında çalışmalı.
- Secrets environment config'te; `.env`, `application-local.*` gibi gerçek secret dosyaları .gitignore kapsamında. Hardcoded password/key yok.
- React görüntüleme kısıtı yalnız UX; backend her request'te auth/ownership doğrular.

## 6. Testlerin raporlanması

| Durum | Kullanım |
|---|---|
| `PASSED` | Çalıştırılmış test + başarı + komut ve mümkünse kısa output |
| `FAILED` | Çalıştırıldı, başarısız; hata ve etki kayıtlı |
| `NOT_RUN` | Çalıştırılmadı; gerekçe, eksik ortam ve sonraki adım açık |

`DONE` için task'ın zorunlu testleri `PASSED` olmalı. Başarısız test silinerek veya koşmadan geçildi gösterilemez. Integration test gerçek MySQL görmeden "transaction kanıtlandı" denemez.
