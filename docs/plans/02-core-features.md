# Uygulama planı P-02 — Auth, katalog, satın alma ve kütüphane

**Task'lar:** TASK-004, TASK-006, TASK-007, TASK-008, TASK-009. TASK-004, TASK-002/003 üzerine bağımsız başlayabilir; testleri izole fixture kullanır. TASK-005 seed'i TASK-006 ve katalog/pazar entegrasyonu için tamamlanmış olmalı. **Hedef:** 21–27 Kasım (esnek).

## 1. Kimlik ve ortak API (TASK-004)

- Spring Security server-side session; BCrypt; `login_enabled`; SYSTEM normal giriş yapamaz.
- Register, login, logout, me; 401/403 ve CSRF çözümü onaylı v1 sözleşmeyle tutarlı.
- Register transaction: users + wallet; başarısızlıkta yarım kullanıcı yok.
- Test: doğru/yanlış parola, disabled account, CSRF, publisher/admin scope negatifleri.

## 2. Wallet primitive (TASK-006)

- Owner user's/publisher's wallets ve SYSTEM hesapları; immutable ledger entry türlerini orijinal SQL constraint'e uygun tut.
- Başarılı satın almada buyer negative delta + payee positive + SYSTEM positive; kaynak FK'leri doğru.
- `@Transactional` kapsamı üst işlemde; cüzdan posting ayrı commit oluşturmasın.
- Lock order, decimal rounding, balance check, dynamic commission snapshot yalnız onaylı TASK-003 kurallarıyla.
- Test: yeterli/yetersiz bakiye, iki alıcı, rollback/ledger conservation.

## 3. Katalog (TASK-007)

- Oyun listesi ve detail; tür/ad filtre ve server pagination; ACTIVE statüsüne uygun görünürlük.
- Frontend liste/detail ve boş/hata/loading durumları.
- Query ve API testleri; UI en basit okunur durumda yeterli.

## 4. Oyun satın alma (TASK-008)

- Oyunun geçerli/aktif olduğundan emin ol, kullanıcı kendi kimliğiyle alım yapar; price ve commission server’dan.
- Buyer wallet, company wallet, SYSTEM wallet, `game_purchases`, 3 wallet entry = tek transaction.
- UNIQUE conflict, insufficient balance, rollback test ve frontend anlamlı durum mesajları.

## 5. Kütüphane ve oturum (TASK-009)

- Purchases üzerinden sahip olunan oyun ve toplam oynama zamanı.
- Start/stop gerçek oyun başlatmaz; `game_sessions.started_at/ended_at` yazar.
- Açık oturum kuralı `OPEN-01` çözüldükten sonra seçilen davranış; 8 saat cap yalnız unclosed stale recovery için, manuel Stop gerçek süreyi yansıtır.
- Test: başkasının session'ını kapatamaz, ikinci aynı purchase session reddi ve onaylanmış cross-game davranış, süre edge cases.

## Paralel geliştirme

Katalog ve auth bağımlılıkları ayrıdır; ancak `GamePurchase`, `WalletPosting`, `CurrentActor` arayüzleri tek taraflı değiştirilemez. Bir ortak servis tek modülde uygulanır; farklı feature'lar sözleşmeden çağırır.

## Tamamlanma kontrolü

İlk gerçek uçtan uca demo: giriş → oyun listele → bakiye göster → satın al → ledger + kütüphane → oyna/durdur; başarısız satın alma tam rollback. Testlerde gerçek DB kanıtı şarttır.
