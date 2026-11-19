# GameHub sistem mimarisi — onaylı yaklaşım

## 1. Temel görünüm

```text
Browser / React + Vite
        | HTTPS/HTTP REST + JSON, session cookie, CSRF
        v
Spring Boot monolith
  feature controllers -> feature services (@Transactional) -> JdbcTemplate repositories
       | cross-feature contracts: identity, wallet, catalog, market, library
       v
MySQL 8.x / InnoDB (14-table baseline)
```

Tek repository; ayrı `backend/`, `frontend/`, `database/`, `docs/`. Uygulama 3 katmanlıdır; veritabanına yalnız backend bağlanır. Microservice, JPA/Hibernate, cache/queue ve gerçek ödeme altyapısı yok.

## 2. Mantıksal modüller (tek deploy)

| Alan | Sorumluluk | Başlıca tablolar | Kritik sınır |
|---|---|---|---|
| identity | kayıt, giriş/çıkış, session, aktör yetkisi | users, publishers | auth kimliği client ID'den gelmez |
| catalog | oyun, tür, yayıncı bilgileri | games, genres, game_genres, publishers | ACTIVE filtreleri, yayıncı sahipliği |
| library | oyun lisansı, oyun oturumu | game_purchases, game_sessions | çift satın alma yok, oturum kuralı açık |
| inventory/market | tekil eşya, ilan, satış | item_types, inventory_items, market_listings, market_trades | ilan ve eşya tek sahip, tek gerçekleşen trade |
| wallet/finance | bakiye, ledger, komisyon | wallets, wallet_entries, platform_settings | tutarlar, üç taraflı transfer, rollback |
| admin/publisher | hesap, demo topup, komisyon, oyun/yayıncı yönetimi | ortak tablolar | backend yetki kontrolü |
| analytics | SQL, view, rol yetkisi, veri üretimi ve kıyas | çoklu tablolar | akademik çıktı; core servisleri gereksiz etkilemez |

Backend feature paketlerine örnek: `identity/`, `catalog/`, `library/`, `market/`, `wallet/`, `admin/`, `analytics/`, sınırlı `common/`; **isimler uygulama iskeletinde netleştirilecek**. Servisler birbirinin tablosuna keyfi yazmamalı; ortak cüzdan yazma kuralları wallet servisinde toplanmalı.

## 3. Finansal transaction kuralı

- Oyun alımı: kullanıcı debiti, yayıncı şirket kredisi, SYSTEM kredisi, `game_purchases` kaydı, **üç** `wallet_entries` kaydı, tek transaction. Fiyat/komisyon satın alma anındaki snapshot'tır.
- Pazar alımı: aktif ilan ve güncel eşya sahibi doğrula, kendi ilanını alma engeli, alıcı debiti, satıcı kredisi, SYSTEM kredisi, `market_trades`, eşyanın yeni sahibi, ilan SOLD, üç ledger kaydı; hepsi tek transaction.
- Demo topup: yalnız admin; pozitif tutar + bakiye değişimi + ledger, tek transaction.
- `@Transactional` Service sınırında, `JdbcTemplate` ile SQL; kritik satırlarda `SELECT ... FOR UPDATE`. İlan/ownership ve cüzdan kilitlerinin **tek, belgelenmiş düzeni** `TASK-003` kapsamında kararlaştırılacak; aynı sırayı kullanan implementation ve gerçek paralel test gerekli.
- `BigDecimal`/DECIMAL kullan; kesin cent yuvarlama politikasını, komisyon oranı semantiğini (`DECIMAL(5,2)` yüzde) ve eşzamanlı aynı kullanıcı işlem sırasını **TASK-003** ile netleştir.
- DB constraints son savunma, service iş kuralları ilk savunma; client gönderdiği mali tutarlar güvenilmez.

## 4. SQL şemasıyla ilişki

Mevcut şema `database/schema.sql` / `sources/372ProjeGamehub (1).sql` içinde tam 14 tablo içerir. `CREATE DATABASE IF NOT EXISTS gamehub; USE gamehub;` satırları vardır. Orijinal SQL'i değiştirmeden sakla. Mevcut DB'ye herhangi bir DDL/migration yürütmeden önce onay al. `docs/database-review.md` statik inceleme risklerini içerir.

**Oturum davranışı:** DB `game_sessions.open_purchase_id` UNIQUE, yalnız aynı `purchase_id` için ikinci açık oturumu engeller. Ara rapordaki "kullanıcı başına tek açık oturum" cümlesi daha kısıtlayıcıdır; nihai iş kuralı **karara bağlanmamış**, API/hata testlerinde konu açılmalıdır. Oyuncuların farklı oyunları aynı anda başlatması mümkün kılınabilir; bunu tamamlanmış karar gibi kodlama.

**Envanter başlangıcı:** Eşya sahipliği başlangıçta sentetik seed kayıtlarıyla kurulur; loot/drop özelliği yok. Pazaryerindeki alımda gerçek sahibi değişir.

## 5. Güvenlik

Spring Security + server-side session; parola BCrypt; HttpOnly session cookie; CSRF etkin; login_enabled=false engeli. Publisher owner, admin, normal player ve SYSTEM için ayrı iş yetkileri; SYSTEM normal giriş yapamaz. MySQL rolleri ayrı `GRANT/REVOKE` ile gösterilir; uygulama kullanıcısı MySQL root olmamalı. CORS/origin/cookie/SameSite/secure ayarları dev/prod koşullarına göre test edilecektir.

## 6. Operasyon ve geliştirme

- Local MySQL 8.x, Java/Spring Boot ve Node/Vite sürümleri uygulama kurulurken seçilip README'ye sabitlenir; kaynaklar yalnız MySQL 8.0.46 ile şema oluşturulduğunu **ara raporda** iddia ediyor, bu oturumda doğrulanmadı.
- Ortam sırları Git dışında. Basit `.env.example`/`application-example` placeholder dosyaları yeterli.
- Python sentetik veri scripti aynı seed ile tekrarlanır, batch insert ve veri bütünlüğü kontrolleriyle doğrulanır.
- Akademik EER/BCNF, view/role SQL ve performans ölçümleri ayrı iş akışında geliştirilebilir ama son raporda çalışan sistemle tutarlı olmalı.

## 7. Bilinçli olarak kullanılmayanlar

Ek `dev` branch, ayrı frontend/backend repository, mikroservis, JPA/Hibernate, Redis, queue, Kubernetes, OAuth, gerçek ödeme/oyun oynatma, tam kapsamlı E2E altyapısı. Gerçek bir gereksinim doğmadıkça eklenmez.
