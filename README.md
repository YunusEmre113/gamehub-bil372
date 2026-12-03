# GameHub — BİL372 Veritabanı Sistemleri projesi

Dijital oyun mağazası ve topluluk pazaryeri: oyun satın alma (sanal cüzdan), kütüphane ve oynama oturumu simülasyonu, tekil eşya envanteri, sabit fiyatlı pazar, yayıncı ve admin panelleri, veritabanı analitiği.

- **Ekip:** Yunus Emre Biçer (241101009), Murat Can Işık (241101013)
- **Son rapor:** [docs/report/final/GameHub_Son_Rapor.pdf](docs/report/final/GameHub_Son_Rapor.pdf)
- **Teslim:** 3 Aralık 2026, 23:59 (Türkiye saati)
- **Teknoloji:** MySQL 8.0 (InnoDB, 14 tablo) · Java 21 + Spring Boot 3.5.7 + JdbcTemplate · React 19 + Vite 7

Kapsam dışı: gerçek oyun çalıştırma/indirme, gerçek ödeme veya para çekme, açık artırma, kullanıcılar arası takas, arkadaş/sohbet, Workshop, loot sistemi.

## Klasörler

| Yol | İçerik |
|---|---|
| `backend/` | Spring Boot REST API ve testleri |
| `frontend/` | React arayüzü ve testleri |
| `database/schema.sql` | 14 tabloluk şema |
| `database/seed/demo_seed.sql` | Tekrar çalıştırılabilir demo verisi |
| `database/scripts/` | Sentetik veri üreticisi ve bütünlük denetimi |
| `database/views/`, `database/security/` | Görünümler; GRANT/REVOKE rolleri ve doğrulama scriptleri |
| `database/queries/`, `database/benchmarks/` | 6 analitik sorgu ve sonuçları; indeks ölçümleri |
| `database/tests/` | Kısıt ve rollback kontrol scriptleri |
| `docs/` | Mimari, API, EER, normalizasyon, sorgu ve indeks belgeleri; son rapor |

## Gereksinimler

JDK 21, Maven 3.9+, Node 24 (npm 11), MySQL 8.0 (`mysql` istemcisi PATH'te), Python 3.12 (yalnız sentetik veri için).

Komutlar proje kök klasöründen çalıştırılır. Örnekler Windows PowerShell içindir. PowerShell `<` yönlendirmesini desteklemediği için SQL dosyaları `source` ile yüklenir.

## 1. Veritabanını kurma (yalnız boş bir ortamda)

> `schema.sql` `gamehub` adlı veritabanını oluşturur ve `USE gamehub` içerir. Bu adda veri tutan bir veritabanınız varsa çalıştırmayın; aşağıdaki "farklı ad" yöntemini kullanın.

```powershell
mysql -u root -p -e "source database/schema.sql"
mysql -u root -p gamehub -e "source database/seed/demo_seed.sql"
```

Farklı bir ad (ör. `gamehub_demo_db`) için şemanın kopyasında adı değiştirin; asıl dosyaya dokunmayın:

```powershell
(Get-Content database\schema.sql -Raw -Encoding utf8) -replace '\bgamehub\b','gamehub_demo_db' | Set-Content $env:TEMP\schema_copy.sql -Encoding utf8
mysql -u root -p -e "source $env:TEMP\schema_copy.sql"
mysql -u root -p gamehub_demo_db -e "source database/seed/demo_seed.sql"
```

Uygulama için root kullanmayın; yalnız veri işlemi yetkili bir hesap açın (parolayı kendiniz seçin):

```powershell
mysql -u root -p -e "CREATE USER 'gamehub_app'@'localhost' IDENTIFIED BY '<parola>'; GRANT SELECT,INSERT,UPDATE,DELETE ON gamehub.* TO 'gamehub_app'@'localhost';"
```

## 2. Uygulamayı çalıştırma

1. terminal (backend):

```powershell
cd backend
$env:GAMEHUB_DB_URL="jdbc:mysql://localhost:3306/gamehub"
$env:GAMEHUB_DB_USER="gamehub_app"
$env:GAMEHUB_DB_PASSWORD='<parola>'
$env:GAMEHUB_COOKIE_SECURE="false"
mvn spring-boot:run
```

2. terminal (frontend):

```powershell
cd frontend
npm ci
npm run dev
```

Tarayıcıda `http://localhost:5173`. Vite `/api` isteklerini `8080`'deki backend'e iletir. HTTPS ortamında `GAMEHUB_COOKIE_SECURE=true` yapın.

### Demo hesapları (yalnız yerel kullanım)

| Hesap | Rol |
|---|---|
| `alice`, `bob`, `carol`, `dave`, `erin` | oyuncu (başlangıç bakiyesi 100.00, envanterli) |
| `pixelforge`, `nebulagames` | yayıncı sorumlusu |
| `admin` | yönetici |

Hepsinin parolası `GameHubDemo!2026`'dır. Gerçek ortamda kullanmayın; repoda yalnız BCrypt özeti vardır. `SYSTEM` teknik hesabı giriş yapamaz.

## 3. Testler

```powershell
cd backend;  mvn test
cd ..\frontend;  npm test;  npm run build
cd ..;  python -m unittest database/scripts/test_generate_data.py
```

MySQL entegrasyon testleri yalnız `GAMEHUB_DB_URL` **tam olarak `gamehub_task001_test`** veritabanını gösterdiğinde çalışır; aksi hâlde atlanır (birim ve API testleri yine koşar). Bu veritabanını yukarıdaki "farklı ad" yöntemiyle kurun (seed yüklemeden) ve test hesabına yalnız bu şemada `SELECT, INSERT, UPDATE, DELETE, CREATE TEMPORARY TABLES, LOCK TABLES` verin. Örnek değişkenler: `.env.example`. Testleri gerçek veri içeren bir veritabanında çalıştırmayın.

## 4. Sentetik veri, sorgular, view ve roller

Ayrıntı: [database/scripts/README.md](database/scripts/README.md). Üretici yalnız adında `synth` geçen, boş bir veritabanına yükler.

```powershell
# bir kez: synth_setup_root.sql icindeki CHANGE_ME'yi degistirip root ile calistirin, sonra synth.cnf.example -> synth.cnf
python database/scripts/generate_data.py --db-config database/scripts/synth.cnf --init-schema --scale 1.0
$cnf = "--defaults-extra-file=database/scripts/synth.cnf"
mysql $cnf gamehub_synth -e "source database/views/views.sql"
mysql $cnf gamehub_synth -e "source database/queries/Q01.sql"            # Q01..Q06
mysql $cnf gamehub_synth -e "source database/queries/validate_queries.sql"
python database/benchmarks/run_benchmark.py --db-config database/scripts/synth.cnf
```

Tam ölçek yaklaşık 1,09 milyon satırdır (ölçülen yükleme süresi 13 dakika). Roller: `database/security/roles_and_grants.sql` (root ile, önce `CHANGE_ME` değiştirilir), doğrulama `verify_app.sql` ve `verify_report.sql`.

Parola içeren dosyaları (`.env`, `synth.cnf`) git'e eklemeyin; değiştirdiğiniz kurulum SQL'lerini commit'lemeyin.

## 5. Raporu yeniden üretme

```powershell
python docs/report/final/diagrams/make_diagrams.py
node docs/report/final/build.mjs
```

Brave, Chrome veya Edge gerekir (farklı konumdaysa `BROWSER_PATH`). Rapor metni `docs/report/final/rapor.md` dosyasındadır.

## Belgeler

| Yol | İçerik |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Katmanlar, paketler, transaction'lar, güvenlik |
| [docs/api.md](docs/api.md) | REST API ve DTO sözleşmesi |
| [docs/eer.md](docs/eer.md) | Kavramsal model ve ilişkisel modele geçiş |
| [docs/normalization.md](docs/normalization.md) | 14 tablonun normal form analizi |
| [docs/analytic-queries.md](docs/analytic-queries.md) | Analitik sorgular ve doğrulamaları |
| [docs/index-benchmark.md](docs/index-benchmark.md) | İndeks ve `EXPLAIN ANALYZE` karşılaştırması |
