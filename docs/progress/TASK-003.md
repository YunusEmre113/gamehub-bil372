# TASK-003 — Ortak sözleşme ve kararlar

- **Durum:** IN_PROGRESS; öneri hazır, kesin API/DTO onayı bekleniyor.
- **Uygulayan / tarih:** Codex (YunusEmre113 oturumu), 2026-11-19
- **İlgili plan ve karar:** `docs/plans/01-foundation.md`; D-02–D-06, D-11; OPEN-01/02/03/06/09
- **Branch / commit / PR:** `feature/TASK-003-contract-proposal`; `87fc3c8`; [taslak PR #3](https://github.com/YunusEmre113/gamehub-bil372/pull/3).

## Yapılan işler

- `docs/interfaces.md`, görev planı, mimari, riskler, gereksinimler ve hocanın iki kişilik katkı şartı incelendi.
- `docs/proposals/TASK-003-v1.md` içinde oturum, para, kilit, zaman, güvenlik, API/DTO ve başlangıç görev sahipliği önerileri somutlaştırıldı. Tüm maddeler `PROPOSED` durumunda; uygulama kodu yazılmadı.

## Dokunulan dosyalar ve başlıca semboller

| Yol | Neden değişti? |
|---|---|
| `docs/proposals/TASK-003-v1.md` | İncelenebilir sözleşme ve iş kuralı önerisi |
| `docs/tasks.md` | Gerçek ilerleme durumu ve öneri bağlantısı |
| `docs/progress/TASK-003.md` | Karar ve test durumu kanıtı |

## Kabul kriterleri

- [x] API/DTO, auth/CSRF, para, zaman, kilit ve açık oturum önerileri hazırlandı.
- [x] Ekip görev sahipliği için dengeli başlangıç önerisi yazıldı.
- [ ] Kullanıcı önemli kararları ve kesin v1 API/DTO sözleşmesini onayladı.
- [ ] Onaylanan kararlar `docs/decisions.md`, `docs/interfaces.md` ve açık konulara işlendi.
- [ ] PR tamamlandı ve iş akışı doğrulandı.

## Test/kanıt

| Komut veya gözlem | Durum | Sonuç |
|---|---|---|
| `git diff --check` | PASSED | Boşluk/hunk hatası bulunmadı |
| Uygulama testleri | NOT_RUN | Bu aşamada yalnız PROPOSED belge değişikliği var; uygulama kodu yok |

## Veri/şema ve güvenlik etkisi

Veritabanı, SQL, çalışan kod ve mevcut güvenlik ayarları değişmedi. Güvenlik ve finans kuralları yalnız öneri olarak yazıldı.

## Bilinen sorunlar ve devam adımı

- Kullanıcı onayı gelmeden `docs/interfaces.md` APPROVED v1 yapılmaz ve önemli sözleşmeler uygulanmaz.
- Murat'ın gerçek katkısı ve iş yükü PR'lerle izlenecek; başlangıç ataması fiili eşit katkı kanıtı değildir.
