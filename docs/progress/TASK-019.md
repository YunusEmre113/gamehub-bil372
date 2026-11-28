# TASK-019 — Son rapor

- **Durum:** DONE (tam rapor yazıldı ve derlendi; Yunus incelemesi 2026-11-28 tamamlandı, engelleyici bulgu yok)
- **Uygulayan / tarih:** Murat (Claude Code yardımıyla); 2026-11-28
- **İlgili plan ve karar:** `docs/plans/05-integration-delivery.md` TASK-019; `docs/delivery.md`; D-22, D-23
- **Branch:** `feature/TASK-019-final-report`
- Önceki parça kayıt: [TASK-019-murat.md](TASK-019-murat.md)

## Yapılan işler

- [x] `docs/report/final/rapor.md`: hocanın rehberindeki sırayla kapak, içindekiler, 1–8 ve ekler.
- [x] `docs/report/final/GameHub_Son_Rapor.pdf`: 36 sayfa (`node docs/report/final/build.mjs`; ek paket yok, Chromium tabanlı tarayıcı gerekir).
- [x] `diagrams/make_diagrams.py`: Elmasri–Navathe gösteriminde 3 EER diyagramı (kategori ve özelleştirme dahil) ve ilişkisel şema.
- [x] Yeni ekran görüntüleri 09–13 (kayıt doğrulama, katalog, detay, kütüphane/cüzdan, yayıncı), `gamehub_synth` üzerinde yalnız okuma.
- [x] SQL, sorgu sonuçları ve planlar rapora dosyalardan otomatik alınır.

## Rapor hazırlanırken bulunan ve düzeltilen yanlışlar

| Yanlış | Doğrusu | Nerede düzeltildi |
|---|---|---|
| Q01/Q03/Q05 açıklamasında "hash join" | Planlarda hash join yok; fark birleştirme sırasından | TASK-017 belgesi, Murat parça metni, rapor |
| "28 ihlal sayımı" | 33 | Murat parça metni, rapor |
| `wallet_entries` "5 ikincil indeks" | 6 | Murat parça metni, rapor |
| `wallet_entries` BCNF (TASK-013) | `{market_trade_id, game_purchase_id} → entry_type` nedeniyle 2NF (yorum notu) | TASK-013 belgesine not, rapor §4.3 — Yunus inceledi ve onayladı (2026-11-28) |

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `mvn test -B` (izole `gamehub_task001_test`) — 2026-11-28 | PASSED | 123/123, 0 skipped |
| `npm test -- --run`, `npm run build` | PASSED | 31/31; build tamam |
| `python -m unittest database/scripts/test_generate_data.py` | PASSED | 7/7 |
| `node docs/report/final/build.mjs` | PASSED | PDF, 36 sayfa; sayfalar PNG'ye çevrilip gözle kontrol edildi |
| Ekran görüntüsü sonrası `gamehub_synth` satır sayıları | PASSED | users 5000, purchases 100000, sessions 350000, entries 472469 (değişmedi) |
| Yunus incelemesi (aşağıdaki bölüm) | PASSED | Engelleyici bulgu yok; PR #23 ve #24 merge edildi |

## Veri/şema ve güvenlik etkisi

Şema ve uygulama kodu değişmedi. Ekran görüntüleri için backend geçici olarak `gamehub_synth`'e bağlandı (kimlik bilgisi yazdırılmadı) ve sonra kapatıldı. PDF ve kaynakta parola yok; öğrenci numaraları ara rapordaki gibidir.

## Açık noktalar

- Teslim biçimi (PDF yeterli mi, DOCX istenir mi) ve dersin yapay zekâ kullanımını belirtme kuralı teyit edilmeli.

## Yunus incelemesi (2026-11-28)

Claude Code yardımıyla, PR #24 başı (`0a44ac8`) üzerinde yapıldı. Sonuç: **engelleyici bulgu yok**; PR #23 ve #24 bu incelemeden sonra merge edildi.

| Kontrol | Sonuç |
|---|---|
| `rapor.md` baştan sona okundu; bölüm sırası `docs/delivery.md` / rehber sırasıyla | Uyumlu (1–8, Ek A–B) |
| Rapordaki 18 görsel ve 16 `include`/`result`/ölçüm dosyası repoda var mı | Hepsi var |
| PDF metni (`pdftotext`): derlenmemiş `<<…>>` işaretçisi | Yok; 36 sayfa |
| PDF sayfaları 1, 7, 11, 22, 27 PNG'ye çevrilip gözle (kapak, EER Şekil 1, ilişkisel şema Şekil 4, Q05 tablosu, ekran görüntüleri) | Okunaklı; tablolar hizalı |
| Sayılar gerçek çıktılarla: 1.089.658 satır, Q01/Q02/Q03/Q04/Q05 ilk satırları, 10/10 doğrulama (1.237.731,65 / 523.918,35 / 2.289.973,56) | Tutuyor |
| "İlk dönem %25, sonra %30 komisyon" iddiası (`gamehub_synth`) | Doğru: 4.631 satış %25 (2025-07-26'ya kadar), 95.369 satış %30 |
| §6.4 test sayıları, PR dalında yeniden çalıştırıldı | `mvn test -B` 123/123, 0 skipped; `npm test` 31/31; build; üretici 7/7 — PASSED |
| §2.7 ara rapor farkları ve kapaktaki öğrenci numaraları, `sources/372ProjeGamehub (1).pdf` ile | 4 madde ve numaralar aynı |
| §4.3 normalizasyon ve TASK-013 düzeltme notu (`wallet_entries` 2NF) | Doğru: `ck_wallet_entries_source` gereği `{market_trade_id, game_purchase_id} → entry_type`, sol taraf süper anahtar değil; `game_purchases`/`market_trades` 2NF yorumu TASK-013 ile tutarlı |
| README: adı geçen dosyalar; PowerShell `Set-Content -Encoding utf8` BOM'unun `mysql source`'u bozup bozmadığı | Dosyalar var; BOM'lu dosya `source` ile sorunsuz çalıştı |
| Güncel dosyalarda gizli bilgi taraması (yerel parola değerleri, token, özel anahtar kalıpları) | Yok; repo PRIVATE. Eski commit'teki deneme parolası OPEN-12 (kabul edilmiş risk) |

Küçük not (engelleyici değil): `docs/delivery.md` demo senaryosu 4'teki "stale 8h recovery (policy onayı sonrası)" ifadesi eskidi; kural TASK-009'da uygulandı.

Teslim öncesi ekipçe yapılacaklar (TASK-020): yapay zekâ kullanım beyanı kuralı ve teslim biçimi teyidi, ortak demo provası, `git archive` ile paket.
