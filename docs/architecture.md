# GameHub sistem mimarisi

## Katmanlar

```text
Tarayıcı: React + Vite
        |  HTTP/JSON (/api), oturum çerezi, CSRF başlığı
        v
Spring Boot: Controller -> Service (@Transactional) -> Repository (JdbcTemplate)
        |  JDBC
        v
MySQL 8.0 / InnoDB (14 tablo, 3 view)
```

Veritabanına yalnız backend bağlanır. SQL açıkça yazılmıştır; JPA/Hibernate kullanılmaz.

## Backend paketleri

| Paket | Sorumluluk | Başlıca tablolar |
|---|---|---|
| `identity` | Kayıt, giriş/çıkış, oturum, aktör ve yetki | users, publishers, wallets |
| `catalog` | Oyun ve tür okuma | games, genres, game_genres |
| `purchase` | Oyun satın alma | game_purchases |
| `library` | Kütüphane, oyun oturumu | game_purchases, game_sessions |
| `market` | Envanter, ilan, pazar satışı | item_types, inventory_items, market_listings, market_trades |
| `wallet` | Bakiye, ledger ve komisyon; cüzdanlara tek yazma noktası | wallets, wallet_entries, platform_settings |
| `publisher`, `admin` | Panel işlevleri | games, users, platform_settings |
| `common` | Ortak biçim, sayfalama ve alan doğrulama | — |

## Finansal transaction'lar

- **Oyun alımı:** lisans kaydı, alıcı borcu, yayıncı ve SYSTEM alacağı ve üç `wallet_entries` satırı tek transaction'dadır. Fiyat ve komisyon satın alma anında sabitlenir.
- **Pazar alımı:** satış kaydı, üç ledger satırı, ilanın `SOLD` olması ve eşyanın yeni sahibi tek transaction'dadır. Komisyon oranı ilan açılırken sabitlenir.
- **Demo bakiye:** yalnız admin; bakiye ve ledger tek transaction'dadır.
- Kritik satırlar `SELECT ... FOR UPDATE` ile kilitlenir, kurallar kilitten sonra yeniden denetlenir. Kilit sırası [api.md](api.md) §1'dedir.
- Para `BigDecimal` / `DECIMAL(12,2)` ile tutulur; komisyon `HALF_UP` ile yuvarlanır.

## Güvenlik

Sunucu tarafı oturum, `HttpOnly` çerez, CSRF koruması, BCrypt parola özeti. Aktör kimliği istekten değil oturumdan gelir; yayıncı sahipliği ve admin yetkisi sunucuda denetlenir. SYSTEM ve kapatılmış hesaplar giriş yapamaz. MySQL rolleri `database/security/roles_and_grants.sql` dosyasındadır.
