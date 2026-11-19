# TASK-003 — Ortak sözleşme ve kararlar

- **Durum:** DONE — onaylı v1 sözleşmesi ve karar kaydı hazır; uygulama işleri sonraki görevlerde.
- **Uygulayan / tarih:** Codex (YunusEmre113 oturumu), 2026-11-19
- **İlgili plan ve karar:** `docs/plans/01-foundation.md`; D-02–D-06, D-11, D-15–D-19
- **Branch / PR:** `feature/TASK-003-contract-proposal`; [PR #3](https://github.com/YunusEmre113/gamehub-bil372/pull/3). Birleşme durumu GitHub'daki gerçek sonuçla teyit edilir.

## Yapılan işler

- Şema ve mevcut taslak arayüzler incelendi; para, komisyon, wallet hareketleri, kilit sırası, oyun oturumu ve güvenlik kuralları kesinleştirildi.
- `docs/interfaces.md` APPROVED v1 olarak HTTP, DTO, hata, CSRF ve servis davranışlarını tek kaynakta topladı.
- D-15–D-19 karara bağlandı; OPEN-01/02/03/04/06/09 durumları güncellendi. Başlangıç görev liderliği `docs/tasks.md` içine işlendi.
- Kullanıcı, teknik inceleme sonrası v1'i kabul etme ve PR'ı birleştirme yetkisi verdi. Murat'ın özel repo daveti henüz kabul edilmediği için karşı üye incelemesi bu PR'da mümkün değildi; uygulama PR'larında katkı ve inceleme izlenecek.

## Dokunulan dosyalar

| Yol | Değişiklik |
|---|---|
| `docs/interfaces.md` | Onaylı v1 API/DTO ve modüller arası davranış |
| `docs/decisions.md` | D-15–D-19 karar, alternatif ve gerekçeleri |
| `docs/risks-and-open-questions.md` | Çözülen açık konular ve kalan riskler |
| `docs/tasks.md` | TASK-003 durumu, ilk görev liderleri |
| `docs/proposals/TASK-003-v1.md` | Tek kaynak için öneri dosyası kaldırıldı; kabul edilen içerik `docs/interfaces.md` içine taşındı |

## Kabul kriterleri

- [x] API/DTO, auth/CSRF, para, zaman, kilit ve açık oturum kararları onaylandı.
- [x] Ekip görev liderleri başlangıç planı belirlendi; gerçek katkı ayrıca ölçülecek.
- [x] Kararlar, v1 arayüzleri ve açık konular tutarlı biçimde kaydedildi.
- [x] PR diff, kapsam ve veri/şema etkisi incelendi; GitHub sonucu ayrıca kaydedilecek.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `git diff --check` | PASSED | Son belge diff'inde whitespace hatası yok |
| `git diff main...HEAD` ve çalışma ağacı incelemesi | PASSED | Belge kapsamı, şema/kod değişikliği yok |
| Uygulama testleri | NOT_RUN | Yalnız sözleşme ve karar belgeleri değişti; çalışan kod etkilenmedi |
| Eşzamanlılık / performans | NOT_RUN | Uygulama TASK-006/008/011/018'de geliştirilecek |

## Veri/şema ve güvenlik etkisi

Veritabanı, SQL, çalışan kod ve mevcut güvenlik ayarları değişmedi. Güvenlik ve finans kuralları sonraki uygulama görevleri için onaylı davranış sınırıdır. Gerçek MySQL eşzamanlılık ve para testleri henüz yapılmadı.

## Bilinen sorunlar ve devam adımı

- Murat'ın özel repoya erişimi daveti kabul edene kadar yok; görev liderliği fiili katkı kanıtı sayılmaz.
- TASK-004/005 uygulamasında v1 kuralları test edilmeli; önemli değişiklikler yeniden onaylanmalı.
