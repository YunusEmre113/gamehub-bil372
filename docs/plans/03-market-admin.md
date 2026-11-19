# Uygulama planı P-03 — Envanter, pazar, publisher ve admin

**Task'lar:** TASK-010, TASK-011, TASK-012. **Hedef:** 23–30 Kasım (esnek). Önkoşullar `docs/tasks.md` tablosundadır.

## TASK-010 — Envanter ve ilan

- Eşya *türü* `item_types`, fiziksel/tekil *kopya* `inventory_items`. Seed ile dağıtılmış kopyaları user inventory'de göster; yeni loot sistemi yok.
- İlan oluştururken inventory item'ın gerçek sahibi actor mı ve başka ACTIVE listing var mı kontrol et. Pazar komisyonunu ilan anında `commission_rate_locked` alanına al.
- Sabit fiyat >0; ACTIVE/SOLD/CANCELLED; ilan iptali yalnız owner ve ACTIVE statüsünde.
- Tek eşya/tek ACTIVE listing DB generated-column unique ile desteklenir; yarış negative test gerekir.

## TASK-011 — Market trade

- Lock listing/item + involved wallets with agreed order. Satıcı != alıcı; status ACTIVE; eşya gerçekten satıcıda mı? Lock sonrası yeniden doğrula.
- Buyer negative delta, seller positive, SYSTEM positive; **3** wallet entries + `market_trades` + listing SOLD + `inventory_items.owner_user_id` buyer, tek DB transaction.
- `commission_rate_locked` kullan; sonradan ayar değişikliği eski ilanlara uygulanmaz.
- Aynı listing'e concurrent 2 buyer testinde yalnız bir satış ve tek ownership transfer.
- Başarısız middle-of-transaction failure testinde tüm veriler aynı kalır.

## TASK-012 — Publisher ve admin

- Publisher oyunlarının kaydını/temel düzenlemesini ve satış/net gelir istatistiklerini **yalnız owner** yönetir. Gereksiz kapsam büyütme yok.
- Admin kullanıcı login_enabled yönetimi, demo topup, iki komisyon ayarı; setting_value VARCHAR olduğundan numeric validation backend'de.
- SYSTEM kullanıcı login-disabled; ayrı platform wallet. Admin onu sıradan player yapamaz.
- Frontend ekranları basit ama gerçek API ile çalışır; testler yetkisiz erişimi reddeder.

## Tespit edilen şema sorunları

`market_listings.seller_id` otomatik owner doğrulaması yapmaz, `wallet_entries` ile `wallets.balance` otomatik mutabakatlı değildir. Bunlar için uygulama transaction, yetki ve SQL validation testleri şarttır; onaysız constraint kaldırma/yeni tablo yaratma çözüm değildir.

## Tamamlanma kontrolü

User A seed item listeler → user B satın alır → item B'de → ilan SOLD → üç wallet hareketi dengeli → B item'ı tekrar listeleyebilir (iş kuralı/önceki history ile uyumlu) → normal user admin/topup yapamaz.
