# TASK-007 — Katalog, oyun/tür filtreleme ekranı ve API

- **Durum:** DONE (izole MySQL dahil tüm backend testleri ve frontend testleri geçti; merge kullanıcı onayına bağlı)
- **Uygulayan / tarih:** Yunus (Claude Code yardımıyla); 2026-11-24
- **İlgili plan ve karar:** `docs/plans/02-core-features.md` §3; `docs/interfaces.md` §2 (sayfalama, hata gövdesi, `q` ≤ 100), §3 (`GameSummary`, `GameDetail`), §4 (`GET /api/genres`, `/api/games`, `/api/games/{gameId}`)
- **Branch / commit / PR:** `feature/TASK-007-catalog`; ilk commit `d2e7c87`; [PR #12](https://github.com/YunusEmre113/gamehub-bil372/pull/12)

## Yapılan işler

- [x] `GET /api/genres` → `{items:[{genreId,name}]}`, `genre_id ASC`.
- [x] `GET /api/games?page,size,q?,genreId?` → `Page<GameSummary>`; yalnız `status='ACTIVE'`, `game_id ASC`; `q` başlıkta kırpılmış, LIKE joker karakterleri (`%`, `_`, `\`) kaçışlı alt dize araması; `genreId` `game_genres` üzerinden `EXISTS` filtresi.
- [x] `GET /api/games/{gameId}` → `GameDetail` (açıklama + türler); ACTIVE değilse veya yoksa 404 `NOT_FOUND`.
- [x] Geçersiz `page/size/q/genreId/gameId` → 400 `VALIDATION_ERROR` + `details` alanı.
- [x] Frontend `Catalog.jsx`: arama, tür seçimi, sayfalama (10'luk), detay görünümü; yükleniyor/boş/hata durumları. Giriş gerektirmez; `App.jsx` altında her zaman görünür.
- [x] Mevcut DataSource'suz HTTP testlerine yeni repository için `@MockitoBean CatalogRepository` eklendi (aksi halde context yüklenmez).

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sınıf/fonksiyon/SQL | Neden değişti? |
|---|---|---|
| `backend/src/main/java/edu/bil372/gamehub/catalog/CatalogRepository.java` | `activeGames`, `countActiveGames`, `activeGame`, `genresOfGame`, `allGenres`, `escapeLike` | Katalog SQL'i (JdbcTemplate, salt okuma) |
| `backend/src/main/java/edu/bil372/gamehub/catalog/CatalogService.java` | `GameSummary`, `GameDetail`, `Genre`, `parseQuery`, `parseId` | Doğrulama, DTO eşleme (string ID, 2 ondalık para) |
| `backend/src/main/java/edu/bil372/gamehub/catalog/CatalogController.java` | 3 GET ucu | REST katmanı; `SecurityConfig` bu GET'lere zaten `permitAll` veriyor |
| `backend/src/test/java/edu/bil372/gamehub/catalog/CatalogHttpTest.java` | 7 test | Sözleşme biçimi, filtre parametreleri, 400/404 |
| `backend/src/test/java/edu/bil372/gamehub/catalog/CatalogMySqlIntegrationTest.java` | 5 test | Gerçek SQL: ACTIVE filtresi, sıralama/sayfalama, tür+arama birleşimi, joker kaçışı, detay türleri |
| `backend/src/test/java/.../GameHubApplicationTest.java`, `identity/AuthHttpTest.java`, `market/MarketHttpTest.java`, `wallet/WalletHttpTest.java` | `@MockitoBean CatalogRepository` | Yeni bean'in DataSource'suz context'te mock'lanması |
| `frontend/src/Catalog.jsx`, `frontend/src/Catalog.test.jsx`, `frontend/src/App.jsx` | `Catalog`, `GameDetail` | Katalog ekranı ve testleri |

## Kabul kriterleri

- [x] Sayfalı katalog + detay API'si (`docs/interfaces.md` ile uyumlu)
- [x] Tür ve ad filtresi, sunucu tarafı sayfalama, yalnız ACTIVE görünürlük
- [x] Frontend liste/detay ve boş/hata/yükleniyor durumları
- [x] API testleri (MockMvc)
- [x] İzole MySQL'de SQL testleri (`CatalogMySqlIntegrationTest`) — PASSED

## Test/kanıt

| Komut veya gözlem | Durum (PASSED/FAILED/NOT_RUN) | Sonuç/kanıt |
|---|---|---|
| `..\.tools\apache-maven-3.9.11\bin\mvn test -B` (`backend/`, `GAMEHUB_DB_URL` tanımsız) | PASSED | 81 test, 0 failure/error, 29 skipped (tüm MySQL entegrasyon sınıfları; yeni `CatalogHttpTest` 7/7) |
| `npm test -- --run` (`frontend/`) | PASSED | 3 dosya, 9 test (yeni `Catalog.test.jsx` 3/3) |
| `npm run build` (`frontend/`) | PASSED | Vite build başarılı |
| `mvn "-Dtest=CatalogMySqlIntegrationTest" test -B` (`backend/`, `GAMEHUB_DB_URL=jdbc:mysql://localhost:3306/gamehub_task001_test`, izole test hesabı; parola ortam değişkeniyle verildi, repoya yazılmadı) — 2026-11-24 | PASSED | 5 test, 0 failure/error/skip, `BUILD SUCCESS`. Her senaryo rollback edilen transaction içinde; yalnız `gamehub_task001_test` adına izin verilir. |
| `mvn test -B` (`backend/`, aynı izole DB ortamı) — 2026-11-24 | PASSED | 81 test, 0 failure/error, **0 skipped** (Auth, Market, Wallet, DemoSeed MySQL entegrasyon testleri dahil); regresyon yok. |
| Tarayıcıda elle uçtan uca | NOT_RUN | TASK-018 kapsamı |

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok; yalnız `SELECT`. Uçlar herkese açık (sözleşme gereği) ve yalnız ACTIVE oyunları döndürür; `description` listede değil yalnız detayda. Kullanıcı girdisi parametreli sorguya bağlanır, LIKE joker karakterleri kaçışlanır. Yeni bağımlılık yok.

## Bilinen sorunlar ve devam adımı

- **Açık nokta:** Sözleşme yalnız oyun `status`'unu söylüyor; yayıncısı `INACTIVE` olan ACTIVE bir oyun şu an katalogda görünür. Gerekirse TASK-012 (publisher/admin) ile birlikte karar verilmeli.
- Arama yalnız başlıkta; `games.title` üzerinde indeks yok ve `%q%` zaten indeks kullanamaz. Ölçüm TASK-017 kapsamında.
- Sonraki: TASK-008 (oyun satın alma) bu `activeGame` görünürlük kuralını tekrar kilitli doğrulamayla kullanacak.
