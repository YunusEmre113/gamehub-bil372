# TASK-015 — Python reproducible batch data generator + integrity audit

- **Durum:** DONE
- **Uygulayan / tarih:** Murat; 2026-11-24
- **İlgili plan ve karar:** docs/plans/04-academic-db.md (TASK-015); docs/data-and-performance.md §2–4; OPEN-05
- **Branch / commit / PR:** `feature/TASK-015-bulk-data`; PR bağlantısı `docs/tasks.md` satırında

## Yapılan işler

- [x] `generate_data.py`: sabit seed'li deterministik ekonomi modeli + çok satırlı batch INSERT (mysql CLI'ya pipe; **yeni pip bağımlılığı yok**, yalnız stdlib).
- [x] CLI: `--seed --scale --batch-size --db-config --database --dry-run --init-schema --audit-only --skip-audit --mysql-bin`.
- [x] Güvenlik: DB adı `synth` içermiyorsa reddeder; dolu tablolara yüklemez; hiçbir DELETE/TRUNCATE yok; parola yalnız option dosyasında (`synth.cnf`, gitignore'da).
- [x] `audit_data.sql`: 14 tablo satır sayısı, R-12 hacim bayrakları, 33 ihlal sayımı (para, komisyon yuvarlama, 3 bacaklı ledger, bakiye = ledger toplamı, sahiplik, tek aktif ilan, oturum kuralları, orphan).
- [x] 10 negatif kısıt denemesi (UNIQUE 1062, CHECK 3819, FK 1452) — hepsi reddedildi.
- [x] `test_generate_data.py`: DB'siz 7 birim testi (yuvarlama, tekrarlanabilirlik, para, ledger, pazar, oturum).
- [x] `synth_setup_root.sql` (yalnız yeni `gamehub_synth` şeması + hesap), `synth.cnf.example`, `README.md`.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Sembol | Neden |
|---|---|---|
| database/scripts/generate_data.py | `build_dataset`, `load_table`, `run_audit`, `run_negative_checks`, `commission_cents` | üretim + yükleme + denetim |
| database/scripts/audit_data.sql | 4 result set (sayılar, gereksinim, ihlaller) | bütünlük raporu |
| database/scripts/test_generate_data.py | `ModelInvariants` | çevrimdışı invariant testleri |
| database/scripts/synth_setup_root.sql, synth.cnf.example, README.md | — | kurulum |
| database/benchmarks/TASK-015-full-load-report.txt | — | gerçek tam ölçek çıktısı |
| .gitignore | `database/scripts/synth.cnf` | kimlik bilgisi sızmasın |

## Kabul kriterleri

- [x] Seed'li, tekrarlanabilir üretim (digest `09db61d2…c563f56`, seed 372, scale 1.0).
- [x] ~350k game_sessions (350.000); birden çok tabloda yüksek hacim: wallet_entries 472.469, game_purchases 100.000, market_listings 54.000, market_trades 40.000, inventory_items 60.000.
- [x] Gerçek sayım, FK/ledger audit, batch kanıtı (batch=2000).

## Test/kanıt

| Komut | Durum | Sonuç |
|---|---|---|
| `python -m unittest database/scripts/test_generate_data.py` | PASSED | 7 test OK |
| `generate_data.py --dry-run --scale 1.0` | PASSED | sayılar yukarıdaki gibi, 28 sn |
| `generate_data.py --init-schema --scale 0.02` (gamehub_synth, MySQL 8.0.46) | PASSED | 33 kontrol 0 ihlal, 10/10 negatif reddedildi (hacim bayrakları küçük ölçekte BELOW — beklenen) |
| `generate_data.py --init-schema --scale 1.0` (boş gamehub_synth) | PASSED | toplam 1.089.658 satır, 780 sn; AUDIT PASSED; 10/10 negatif reddedildi (`database/benchmarks/TASK-015-full-load-report.txt`) |

Yükleme süreleri: game_sessions 28.7 sn, wallet_entries **715 sn** (5 ikincil indeks + 4 FK, 472k satır; en yavaş tablo).

## Veri/şema ve güvenlik etkisi

Şema değişikliği yok. Yalnız yeni izole `gamehub_synth` şeması ve ayrı hesap (kullanıcı root ile kurdu; smoke verisi onayla DROP/CREATE ile sıfırlandı — yalnız bu şema). `gamehub` ve test DB'sine dokunulmadı. Dump Git'te yok.

## Bilinen sorunlar ve devam adımı

- Modelde ücretsiz oyun yok (fiyat ≥ 4.99): 0.00 ledger bacağı semantiği belirsiz olduğu için kapsam dışı bırakıldı.
- Komisyon oranı snapshot çeşitliliği için %25/%30 karışık; sentetik kullanıcılar demo BCrypt hash'ini paylaşır.
- Aynı DB'yi tekrar yüklemek için şemayı boşaltmak gerekir (generator silmez).
- TASK-016 (Yunus, Q01–Q05) ve TASK-017 bu DB'yi kullanır; seed 372/scale 1.0 ile aynı veri yeniden üretilebilir.
