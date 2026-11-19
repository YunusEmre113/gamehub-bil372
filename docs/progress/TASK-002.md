# TASK-002 — Minimum çalışan iskelet

- **Durum:** DONE; frontend/backend build ve smoke testleri çalıştı, PR açıldı. Merge bekliyor.
- **Uygulayan / tarih:** Codex (YunusEmre113 oturumu), 2026-11-19
- **İlgili plan ve karar:** `docs/plans/01-foundation.md`; D-02, D-07, D-10, D-11
- **Branch / commit / PR:** `feature/TASK-002-foundation`; `decebf6`; [PR #2](https://github.com/YunusEmre113/gamehub-bil372/pull/2) açık.

## Yapılan işler

- Java 21, Spring Boot, REST/JdbcTemplate/Security ve JUnit 5 bağımlılıklarıyla minimum backend modülü oluşturuldu. Uygulama SQL şemasını otomatik çalıştırmıyor; bağlantı bilgileri ortam değişkenlerinden geliyor.
- React/Vite frontend modülü, kilit dosyası, basit açılış görünümü ve Vitest/Testing Library smoke testi eklendi.
- `.env.example` yer tutucuları ve README geliştirme komutları eklendi.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon | Neden değişti? |
|---|---|---|
| `backend/pom.xml`, `backend/src/main/java/edu/bil372/gamehub/GameHubApplication.java` | `main` | Spring Boot başlangıcı |
| `backend/src/main/resources/application.properties` | datasource ayarları | Sırları dosyadan ayırma, SQL auto-init kapalı |
| `backend/src/test/java/edu/bil372/gamehub/GameHubApplicationTest.java` | `contextLoads` | DB'ye dokunmadan bağlam smoke testi |
| `frontend/` | `App`, `App.test` | React/Vite başlangıcı ve görünüm smoke testi |
| `.env.example`, `README.md` | yapılandırma komutları | Geliştirici başlangıcı |
| `docs/tasks.md`, `docs/progress/TASK-002.md` | durum kaydı | Gerçek ilerleme |

## Kabul kriterleri

- [x] Tek repoda backend ve frontend iskeleti.
- [x] Sır içermeyen yapılandırma örneği.
- [x] Frontend build ve smoke testi çalıştı.
- [x] Backend Maven testi ve build doğrulandı.
- [x] PR açıldı.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `npm install --no-audit --no-fund --fetch-retries=0 --fetch-timeout=15000` | PASSED | 148 paket kuruldu, lockfile üretildi |
| `npm run build` | PASSED | Vite 7.2.2; 28 modül dönüştürüldü |
| `npm test` | PASSED | 1 test dosyası, 1 test geçti |
| `.tools/apache-maven-3.9.11/bin/mvn.cmd test package -DskipTests=false` | PASSED | BUILD SUCCESS; 1 test, 0 hata, 0 atlama; JAR üretildi |
| Backend gerçek MySQL bağlantısı | NOT_RUN | İzole MySQL hedefi yok; context smoke testi DB auto-config kapalı çalıştı |

## Veri/şema ve güvenlik etkisi

SQL dosyaları değiştirilmedi, DDL çalıştırılmadı. Security yalnız bağımlılık olarak eklendi; TASK-004 auth akışı uygulanmadı.

## Bilinen sorunlar ve devam adımı

- Maven sisteme kurulmadı; yalnız Git dışında tutulan `.tools/` içine alındı. Başka geliştiriciler sistem Maven kullanabilir.
- Feature branch GitHub'a push edildi ve PR #2 açıldı; merge sonrası `main` üzerinden devam edilmeli.
