# Sentetik veri, analitik sorgular ve indeks ölçüm planı

## 1. Resmi asgari koşullar

Kaynak rehber: ana işlem tablolarında **en az 250.000 sentetik kayıt**, **Bulk/Batch Insert**, demo için `EXPLAIN`/execution plan, indeks maliyet kıyasları ve **en az 5 non-trivial** analitik sorgu. Sorgular 3+ tablo JOIN, alt sorgu ve GROUP BY/HAVING veya window fonksiyonu gibi ileri teknikleri göstermelidir. Rehberin "ana işlem tablolarında" ifadesinin **her tabloda mı topluca mı** olduğu belirsiz; tek `game_sessions` tablosuna güvenme.

## 2. Önerilen veriler (hedef, çalıştırılmış sonuç değil)

| Tablo | Hedef/rol | Tutarlılık notu |
|---|---:|---|
| users | ~5.000 | benzersiz username/email; biri login-disabled SYSTEM, admin ayrı |
| publishers | makul sayıda (ör. 50–150) | `owner_user_id` gerçek kullanıcıya bağlı |
| games | ~500 | ACTIVE/INACTIVE, yayıncıya bağlı |
| genres / game_genres | katalogla orantılı | her bağlantı geçerli ve tekil |
| game_purchases | ~100.000 | UNIQUE(user_id,game_id), tutar snapshot'ı ve ödeme eşitliği |
| game_sessions | **~350.000** | yalnız satın alınmış oyunlar; started<=ended; tek açık/purchase |
| item_types / inventory_items | ör. 1.500 / 60.000+ | tekil sahiplik; seed ile başlangıç dağıtımı |
| market_listings | ör. 50.000+ | tek aktif ilan/item, fiyat pozitif, komisyon kilitli |
| market_trades | ~40.000 | bir ilan bir kez, seller!=buyer, eşya son sahibi doğru |
| wallets | her gerekene 1 | user XOR publisher, nonnegative balance |
| wallet_entries | **~420.000+** | 100k oyun + 40k pazar satışı × 3 kayıt = 420k (topup hariç); FK ve ledger tutarlılığı |

Bunlar **taslak hedeflerdir**, kesin toplama süresi/kapasitesi ölçülmedi. Daha hızlı ve güvenilir bir seçenek gerekiyorsa akademik şartı riske atmadan ve kullanıcıya bildirerek revize et. Envanter öğeleri loot ile değil seed ile dağıtılır.

## 3. Veri üretme stratejisi

- Python betiği; sabit random seed, CLI ayarları (`--seed`, `--scale`, `--batch-size`, `--db-config`, `--dry-run` öneri), deterministic ID/reference planı.
- Ayrı bir **izole sentetik veri DB'si**. İlk aşamada 100–1.000 satırlık smoke yükleme; sonra kademeli 10k ve büyük ölçek.
- Referanslar kurulmadan child satır üretme: users/publishers/games/genres → purchases+wallets → sessions/item_types/inventory → listings/trades → ledger.
- Gerçek uygulamadaki transfer kurallarını taklit ederken `wallet_entries` ve son balance mutabakatını kontrol et. Gerekirse önce synthetic ekonomik olay modeli üretip bunu SQL transaction/batch kayıtlara projekte et.
- Seed kaynakları: admin ve login-disabled SYSTEM + sistem wallet; normal users/publishers wallets, genre/catalog/demo games, item copies. **Orijinal DDL'yi değiştirme.** Seed dosyaları ilk oluşturulduğunda task progress'te hangi başlangıç verisinin eklendiğini belirt.
- Batch boyutunu parametreleştir (başlangıç önerisi 1.000–5.000) ve sistem kaynaklarına göre ayarla. Tekil HTTP endpoint üzerinden 350k request gönderme.
- Verileri Git'e huge SQL dump olarak commit etme. Yalnız üretici script, seed/config şablonları, küçük fixture ve ölçüm/özet kanıtları versiyonla.

## 4. Yükleme sonrası otomatik kontrol listesi

- Her tablo için satır sayısı; R-12 koşulunun kanıtı.
- Orphan FK oluşmadığı (FK enforcement açık); UNIQUE/CHECK ihlalini dene ve reddedildiğini gözle.
- Oyun satışı: `price_paid = commission_amount + publisher_payout`; pazaryeri: `price_paid = commission_amount + seller_payout`.
- Aktif ilanda `market_listings.seller_id = inventory_items.owner_user_id` (satılmamışsa); SOLD olan ilanın tarihsel satıcısı eski sahip olabilir.
- `market_trades` -> ilgili listing tek ve SOLD; alıcı satıcı değil; aynı item iki aktif ilanda değil.
- Wallet'larda negatif değer yok; ledger signed delta toplamı ile bakiye eşitliği **başlangıç bakiyeleri dahil** karşılaştırılır. Düzenli olmayan seed topup farklarını raporla.
- Aynı `game_purchases` için çift kayıt yok; `game_sessions` açık oturum davranışı şemaya uygun.

## 5. Analitik SQL sorgu tasarımları (uygulanmadı)

| Q-ID | Analitik soru | >=3 tablo örneği | Gösterilecek SQL yapıları |
|---|---|---|---|
| Q01 | En yüksek net satış gelirine sahip oyunlar/yayıncılar | game_purchases+games+publishers | JOIN, GROUP BY, HAVING, ORDER BY |
| Q02 | Tür bazında oyun oynama ve aktif oyuncu oranları | game_sessions+game_purchases+games+game_genres+genres | JOIN, GROUP BY, alt sorgu / CTE |
| Q03 | Pazar eşya türlerine göre işlem hacmi, ortalama fiyat ve komisyon | market_trades+market_listings+inventory_items+item_types | JOIN, GROUP BY, HAVING |
| Q04 | Oyuncuların toplam harcaması ve kendi dilimine göre sırası | users+game_purchases+wallet_entries (+ trades) | JOIN, subquery, window (`RANK`/`DENSE_RANK`) |
| Q05 | Yayıncıların dönem bazlı satışları ve eğilimleri | publishers+games+game_purchases+wallets | JOIN, CTE/subquery, `LAG` veya aggregate window |

Her Q için açıkça **gerçek** çalıştırılan SQL, açıklama, iş sonucu doğrulaması, kullandığı tablolar, plan ve indeks kıyaslarını kaydet. Q04'te bir işlemin üç `wallet_entries` satırından dolayı çift sayılmamasına dikkat et. Yukarıdaki ifadeler fikir; exact SQL değildir.

## 6. Karşılaştırılabilir indeks ölçümü

1. Gerçekçi büyük veri ve seçicilikle çalış; veri hacmi ve MySQL sürümünü kaydet.
2. SQL ve parametreleri sabit tut; iki farklı erişim planı gerçekten kullanıldığını doğrula. Gerekirse `IGNORE INDEX`/`USE INDEX` denemeleri yapılabilir; şemadan indeks silme zorunlu değildir.
3. `EXPLAIN ANALYZE` ile gerçek yürütme planı ve süreleri al; plan sonuçları varsa depola. `EXPLAIN FORMAT=JSON` maliyet kestirimlerini ayrıca alabilirsin; optimizer cost ≠ duvar saati.
4. Her karşılaştırmayı birden çok kez (öneri 5, ilk deneme warm-up) yap, veri/sorgu aynı kalmalı; warm/cold cache etkisini yaz. Tek ölçümden genelleme yapma.
5. İndeksli/indekssiz plan, estimated/actual rows, access type, süre, değişkenler ve seçilen indeks kaydet. İndeks **hızlandırmadıysa** da dürüstçe raporla.
6. Çalıştırmadığın ölçümleri ya da tahminleri sonuç olarak yazma.

## 7. Üretilmesi beklenen artefaktlar (henüz yok)

- `database/scripts/generate_data.py` ve opsiyonel küçük seed SQL/Python.
- `database/queries/Q01.sql` ... `Q05.sql`.
- `database/benchmarks/` altında ölçüm metodolojisi ve gerçek çıktılar (küçük metin/CSV).
- `docs/progress/TASK-015.md`, `TASK-016.md`, `TASK-017.md`.
- Son rapora aktarılacak tablolar, yürütme planları ve yöntem açıklaması.
