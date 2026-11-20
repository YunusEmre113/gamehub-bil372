# TASK-004 — Spring Security, oturum ve auth API

- **Durum:** DONE — TASK-004 kabul testleri geçti; TASK-005 seed'iyle demo entegrasyon kontrolü sonraki iş.
- **Uygulayan / tarih:** Codex (Yunus liderliği), 2026-11-20
- **İlgili plan ve karar:** `docs/plans/02-core-features.md`; D-04, D-18; `docs/interfaces.md` v1
- **Branch / commit / PR:** `feature/TASK-004-auth-session`; `adb8946`; [taslak PR #5](https://github.com/YunusEmre113/gamehub-bil372/pull/5).

## Yapılan işler

- Spring Security session ve BCrypt ile JSON `register/login/logout/me/csrf` uçları eklendi. Kimlik session'dan alınır; login session ID ve CSRF token yeniler, logout oturumu kapatır.
- Kayıtta kullanıcı ve kullanıcı cüzdanı `@Transactional` aynı işlemde yazılır. Şifre hash'i saklanır; `SYSTEM` ve devre dışı kullanıcı girişi reddedilir.
- `CurrentActor`, `PublisherOwnership` ve admin rota yetkisi güncel DB durumunu denetler. Devre dışı bırakılmış kullanıcının mevcut session'ı geçersiz kılınır.
- Vite `/api` proxy, `HttpOnly`/`SameSite=Lax` cookie ve HTTPS için `GAMEHUB_COOKIE_SECURE` ayarı eklendi. Plan TASK-004'ün TASK-005'ten bağımsız başlayabileceğini açıkça belirtiyor.
- DBeaver'ın kayıtlı bağlantısıyla şifreyi paylaşmadan çalıştırılabilen `database/tests/TASK-004-dbeaver-isolated-check.sql` hazırlandı. Bu yalnız MySQL transaction/şema kontrolüdür; Java servisinin gerçek JDBC işleminin kanıtı değildir.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/ayar | Neden değişti? |
|---|---|---|
| `backend/src/main/java/edu/bil372/gamehub/identity/` | `AuthController`, `AuthService`, `AuthRepository`, `SecurityConfig`, `CurrentActor`, `PublisherOwnership`, `AccountStatusFilter`, hata sınıfları | Auth ve yetki davranışı |
| `backend/src/test/java/edu/bil372/gamehub/identity/` | `AuthHttpTest`, `AuthServiceTest`, `AuthorizationTest`, `AuthMySqlIntegrationTest` | Pozitif/negatif ve izole DB testleri |
| `backend/src/main/resources/application.properties`, `.env.example` | Session cookie ve bağlantı ayarları | Güvenli dev/HTTPS kurulumu |
| `frontend/vite.config.js` | `/api` proxy | Aynı origin geliştirme akışı |
| `database/tests/TASK-004-dbeaver-isolated-check.sql` | Tam nitelikli test DB tablo adları, `START TRANSACTION`/`ROLLBACK` | DBeaver ile güvenli DB smoke kontrolü |
| `docs/plans/02-core-features.md`, `README.md`, `docs/tasks.md` | Bağımlılık/gerçek durum | Plan ile görev kaydını hizalama |

## Kabul kriterleri

- [x] Register/login/logout/me, BCrypt, session, CSRF ve standart hata gövdeleri uygulandı.
- [x] Disabled/SYSTEM, yanlış parola, CSRF, session yenileme, admin ve publisher scope negatif testleri yazıldı ve mock ortamda çalıştı.
- [x] İzole MySQL'de register'ın user+wallet atomikliği ve wallet hatasında rollback gözlendi.

TASK-005 seed'iyle auth demo entegrasyon kontrolü, TASK-005 tamamlandıktan sonraki ortak doğrulamaya bırakıldı. TASK-004 planı seed'i bu görevin bağımlılığı olarak tanımlamaz.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç/kanıt |
|---|---|---|
| `.tools/apache-maven-3.9.11/bin/mvn.cmd test` (`backend/`) | PASSED | 13 toplam, 11 geçti, 2 MySQL testi hedef/kimlik bilgisi yokluğunda SKIPPED. |
| `..\.tools\apache-maven-3.9.11\bin\mvn.cmd test` (`backend/`, şema adı düzeltmesinden sonra) | NOT_RUN | `testCompile` 5 dosyayı derledi; Surefire `GameHubApplicationTest` başlangıcından sonra çıktı vermeden takıldığı için komut kesildi. Önceki PASS bu yeniden denemenin sonucu değildir. |
| `.tools/apache-maven-3.9.11/bin/mvn.cmd package -DskipTests=false` | PASSED | JAR üretildi; aynı test sonucu. |
| `npm run build` ve `npm test` (`frontend/`) | PASSED | Vite build başarılı; 1 smoke test geçti. |
| MySQL CLI: `SELECT DATABASE()` on izole hedef, parolasız | FAILED | `ERROR 1045` erişim reddi; şema veya veri değişmedi. İlk deneme URL'si örnek `gamehub_test_isolated` adını taşıyordu; gerçek kurulu test şeması `gamehub_task001_test` olarak düzeltildi. |
| `..\.tools\apache-maven-3.9.11\bin\mvn.cmd "-Dtest=AuthMySqlIntegrationTest" test` (`backend/`, kullanıcı PowerShell çıktısı, 2026-11-20 11:02 ve 11:03) | PASSED | `gamehub_task001_test` bağlantısı kuruldu; iki ayrı çalıştırmada da 2 test, 0 failure/error/skip, `BUILD SUCCESS`. Kayıt user+wallet ve wallet hatasında rollback test edildi. |
| DBeaver `database/tests/TASK-004-dbeaver-isolated-check.sql` (Alt+X, `localhost`, 2026-11-20 10:52) | PASSED | `isolated_table_count=14`; `before_rollback`: users=1, wallets=1; `after_rollback`: users=0, wallets=0. |

Kullanıcı aynı PowerShell oturumunda tam Maven testlerini de başarılı çalıştırdığını bildirdi; son özet satırları paylaşılmadığından sayı bu kayda eklenmedi. Önceki tam suite sonucu ile gerçek MySQL'e karşı iki entegrasyon testinin ayrı başarı çıktısı yukarıda kayıtlı.

## Veri/şema ve güvenlik etkisi

`database/schema.sql` değiştirilmedi; `gamehub_task001_test` üzerinde geçici kullanıcı ve cüzdan kayıtları oluşturulup `ROLLBACK` ile geri alındı. Java testi de aynı izole DB'ye bağlandı; test transaction'ları rollback oldu. `gamehub` üzerinde DDL/DML çalıştırılmadı. Auth, session ve CSRF kodu onaylı v1 sözleşmesini uygular; dış servise veri gönderilmedi. Parola veya token repo'ya eklenmedi. Kullanıcı yerel, yalnız test şemasına yetkili MySQL test hesabını kullandı. Entegrasyon testi yalnız URL'si `gamehub_task001_test` olan DB'de başlar ve önce `SELECT DATABASE()` ile hedefi doğrular.

## Bilinen sorunlar ve devam adımı

- TASK-005 seed'i henüz hazır olmadığı için seed'li auth demo entegrasyon kontrolü çalıştırılmadı; P-02 planında TASK-004'ün bitiş bağımlılığı değildir.
- DBeaver SQL kontrolü ile Java `AuthMySqlIntegrationTest` ayrı ayrı geçti; testler yalnız kayıt ve geri almayı gerçek MySQL'de doğrular, tüm auth HTTP akışının gerçek DB smoke'u değildir.
- Frontend henüz auth ekranı içermez; TASK-004 API'yi hazırlar, ürün ekranları sonraki görevlerde gelir.
