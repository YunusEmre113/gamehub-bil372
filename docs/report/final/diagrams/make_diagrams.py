#!/usr/bin/env python3
"""Rapor diyagramlari: kavramsal EER (Elmasri-Navathe gosterimi) ve iliskisel sema.

Yalniz standart kutuphane; SVG uretir. Calistirma:
    python docs/report/final/diagrams/make_diagrams.py
Sema degisirse bu dosyadaki tanimlar elle guncellenmelidir (database/schema.sql ile eslesir).
"""
from pathlib import Path
from xml.sax.saxutils import escape

OUT = Path(__file__).resolve().parent
FONT = "font-family='Segoe UI, Arial, sans-serif'"


class Svg:
    def __init__(self, width, height):
        self.width, self.height = width, height
        self.lines, self.shapes = [], []

    def text(self, x, y, value, size=13, weight="normal", anchor="middle", style="", layer=None):
        (self.shapes if layer is None else layer).append(
            f"<text x='{x}' y='{y}' {FONT} font-size='{size}' font-weight='{weight}' "
            f"text-anchor='{anchor}' fill='#111' {style}>{escape(value)}</text>")

    def line(self, points, double=False, dashed=False):
        path = " ".join(f"{x},{y}" for x, y in points)
        dash = " stroke-dasharray='6,4'" if dashed else ""
        if double:
            self.lines.append(f"<polyline points='{path}' fill='none' stroke='#333' stroke-width='5'/>")
            self.lines.append(f"<polyline points='{path}' fill='none' stroke='#fff' stroke-width='2'/>")
        else:
            self.lines.append(f"<polyline points='{path}' fill='none' stroke='#333' stroke-width='1.3'{dash}/>")

    def save(self, name):
        body = "\n".join(self.lines + self.shapes)
        (OUT / name).write_text(
            f"<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 {self.width} {self.height}' "
            f"width='{self.width}' height='{self.height}'>\n"
            f"<rect width='100%' height='100%' fill='#ffffff'/>\n{body}\n</svg>\n", encoding="utf-8")


# ---------- Chen / EER sekilleri ----------
def entity(svg, x, y, name, w=150, h=44, weak=False):
    svg.shapes.append(f"<rect x='{x - w / 2}' y='{y - h / 2}' width='{w}' height='{h}' "
                      "fill='#e8eefc' stroke='#1f3a8a' stroke-width='1.6'/>")
    if weak:
        svg.shapes.append(f"<rect x='{x - w / 2 + 4}' y='{y - h / 2 + 4}' width='{w - 8}' height='{h - 8}' "
                          "fill='none' stroke='#1f3a8a' stroke-width='1'/>")
    svg.text(x, y + 5, name, 13, "bold")


def relationship(svg, x, y, name, w=116, h=52):
    pts = f"{x},{y - h / 2} {x + w / 2},{y} {x},{y + h / 2} {x - w / 2},{y}"
    svg.shapes.append(f"<polygon points='{pts}' fill='#fff4d6' stroke='#92600a' stroke-width='1.4'/>")
    svg.text(x, y + 4, name, 11)


def attribute(svg, owner, x, y, name, key=False, derived=False):
    w = max(70, len(name) * 6.6 + 16)
    svg.line([owner, (x, y)])
    dash = " stroke-dasharray='5,3'" if derived else ""
    svg.shapes.append(f"<ellipse cx='{x}' cy='{y}' rx='{w / 2}' ry='14' fill='#ffffff' "
                      f"stroke='#444' stroke-width='1.1'{dash}/>")
    style = "text-decoration='underline'" if key else ""
    svg.text(x, y + 4, name, 11, style=style)


def card(svg, x, y, value):
    svg.shapes.append(f"<circle cx='{x}' cy='{y}' r='9' fill='#ffffff'/>")
    svg.text(x, y + 4.5, value, 13, "bold")


def circle(svg, x, y, letter):
    svg.shapes.append(f"<circle cx='{x}' cy='{y}' r='16' fill='#fde2e2' stroke='#991b1b' stroke-width='1.5'/>")
    svg.text(x, y + 5, letter, 14, "bold")


def subset(svg, x, y, angle):
    svg.shapes.append(f"<path d='M -7 -6 L 0 -6 A 6 6 0 0 1 0 6 L -7 6' fill='none' stroke='#111' "
                      f"stroke-width='1.4' transform='translate({x},{y}) rotate({angle})'/>")


def legend(svg, x, y):
    svg.text(x, y, "Gösterim: dikdörtgen = varlık, baklava = ilişki, elips = öznitelik, altı çizili = anahtar, "
                   "kesikli elips = türetilmiş, çift çizgi = tam katılım, 1/N/M = çokluk.", 11, anchor="start")


def eer_catalog():
    s = Svg(1060, 700)
    user, pub, game, genre = (170, 150), (170, 420), (560, 420), (900, 420)
    purchase, session = (560, 150), (900, 150)
    # relationships
    owns, publishes, has_genre = (170, 285), (365, 420), (735, 420)
    makes, of_game, played = (365, 150), (560, 285), (735, 150)
    s.line([user, owns]); s.line([owns, pub], double=True)
    s.line([pub, publishes]); s.line([publishes, game], double=True)
    s.line([game, has_genre]); s.line([has_genre, genre])
    s.line([user, makes]); s.line([makes, purchase], double=True)
    s.line([game, of_game]); s.line([of_game, purchase], double=True)
    s.line([purchase, played]); s.line([played, session], double=True)
    for x, y, v in [(184, 190, "1"), (184, 385, "N"), (265, 408, "1"), (466, 408, "N"), (660, 408, "M"),
                    (808, 408, "N"), (265, 138, "1"), (466, 138, "N"), (574, 385, "1"), (574, 190, "N"),
                    (660, 138, "1"), (808, 138, "N")]:
        card(s, x, y, v)
    for pos, name in [(owns, "SAHİPTİR"), (publishes, "YAYIMLAR"), (has_genre, "TÜRÜ"),
                      (makes, "YAPAR"), (of_game, "KONUSU"), (played, "OYNANIR")]:
        relationship(s, *pos, name)
    for (x, y, name, key) in [(60, 50, "user_id", True), (150, 40, "username", True), (245, 50, "email", True),
                              (55, 100, "password_hash", False), (300, 95, "created_at", False),
                              (60, 200, "login_enabled", False), (60, 240, "is_admin", False)]:
        attribute(s, user, x, y, name, key)
    for (x, y, name, key) in [(60, 490, "publisher_id", True), (150, 520, "name", False), (240, 490, "status", False)]:
        attribute(s, pub, x, y, name, key)
    for (x, y, name, key) in [(420, 505, "game_id", True), (500, 540, "title", False), (590, 560, "description", False),
                              (680, 540, "price", False), (700, 495, "cover_url", False), (440, 570, "status", False),
                              (545, 610, "created_at", False)]:
        attribute(s, game, x, y, name, key)
    for (x, y, name, key) in [(860, 500, "genre_id", True), (975, 500, "name", True)]:
        attribute(s, genre, x, y, name, key)
    for (x, y, name, key, der) in [(430, 55, "purchase_id", True, False), (535, 40, "price_paid", False, False),
                                   (660, 55, "commission_rate", False, False), (395, 215, "purchased_at", False, False),
                                   (745, 196, "commission_amount", False, True), (700, 265, "publisher_payout", False, True)]:
        attribute(s, purchase, x, y, name, key, der)
    for (x, y, name, key, der) in [(840, 60, "session_id", True, False), (955, 60, "started_at", False, False),
                                   (970, 230, "ended_at", False, False), (890, 265, "süre", False, True)]:
        attribute(s, session, x, y, name, key, der)
    entity(s, *user, "KULLANICI"); entity(s, *pub, "YAYINCI"); entity(s, *game, "OYUN"); entity(s, *genre, "TÜR")
    entity(s, *purchase, "SATIN ALMA"); entity(s, *session, "OYUN OTURUMU")
    legend(s, 20, 675)
    s.save("eer-1-katalog.svg")


def eer_market():
    s = Svg(1060, 660)
    game, itype, copy = (140, 150), (500, 150), (880, 150)
    user, listing, sale = (500, 360), (880, 360), (880, 560)
    defines, instance, listed = (320, 150), (690, 150), (880, 255)
    holds, sells, closes, buys = (690, 255), (690, 360), (880, 465), (600, 560)
    s.line([game, defines]); s.line([defines, itype], double=True)
    s.line([itype, instance]); s.line([instance, copy], double=True)
    s.line([copy, listed]); s.line([listed, listing], double=True)
    s.line([user, (500, 255), holds]); s.line([holds, copy], double=True)
    s.line([user, sells]); s.line([sells, listing], double=True)
    s.line([listing, closes]); s.line([closes, sale], double=True)
    s.line([user, (500, 560), buys]); s.line([buys, sale], double=True)
    for x, y, v in [(235, 138, "1"), (402, 138, "N"), (598, 138, "1"), (785, 138, "N"), (894, 195, "1"),
                    (894, 320, "N"), (514, 300, "1"), (790, 200, "N"), (590, 348, "1"), (785, 348, "N"),
                    (894, 400, "1"), (894, 525, "1"), (486, 440, "1"), (760, 548, "N")]:
        card(s, x, y, v)
    for pos, name in [(defines, "TANIMLAR"), (instance, "KOPYASI"), (listed, "İLAN EDİLİR"),
                      (holds, "ELİNDE TUTAR"), (sells, "SATICI"), (closes, "SATILIR"), (buys, "ALICI")]:
        relationship(s, *pos, name)
    for (x, y, name, key) in [(430, 60, "item_type_id", True), (535, 45, "name", False), (620, 70, "rarity", False)]:
        attribute(s, itype, x, y, name, key)
    for (x, y, name, key) in [(820, 55, "inventory_item_id", True), (970, 65, "acquired_at", False)]:
        attribute(s, copy, x, y, name, key)
    for (x, y, name, key) in [(995, 290, "listing_id", True), (1005, 335, "price", False), (1000, 385, "status", False),
                              (975, 430, "created_at", False), (785, 305, "closed_at", False)]:
        attribute(s, listing, x, y, name, key)
    attribute(s, listing, 780, 440, "commission_rate_locked")
    for (x, y, name, key, der) in [(995, 510, "trade_id", True, False), (1000, 560, "price_paid", False, False),
                                   (985, 610, "traded_at", False, False), (720, 615, "commission_rate", False, False),
                                   (860, 630, "commission_amount", False, True), (720, 505, "seller_payout", False, True)]:
        attribute(s, sale, x, y, name, key, der)
    s.text(140, 200, "(ayrıntı: Şekil 1)", 11)
    s.text(430, 400, "(ayrıntı: Şekil 1)", 11)
    entity(s, *game, "OYUN"); entity(s, *itype, "EŞYA TÜRÜ"); entity(s, *copy, "EŞYA KOPYASI")
    entity(s, *user, "KULLANICI"); entity(s, *listing, "PAZAR İLANI"); entity(s, *sale, "PAZAR SATIŞI")
    s.text(20, 650, "Gösterim Şekil 1 ile aynıdır. Bir eşya kopyasının zaman içinde çok ilanı, aynı anda en fazla bir "
                    "ACTIVE ilanı olabilir.", 11, anchor="start")
    s.save("eer-2-pazar.svg")


def eer_wallet():
    s = Svg(1060, 720)
    user, pub, union = (190, 80), (430, 80), (310, 175)
    wallet, entry = (310, 340), (660, 340)
    spec = (660, 440)
    sub_buy, sub_trade, sub_top = (330, 535), (660, 535), (940, 535)
    purchase, sale, admin = (330, 665), (660, 665), (940, 665)
    # category (union)
    s.line([user, union]); s.line([pub, union])
    s.line([union, (310, 225)])
    subset(s, 310, 204, 90)
    owner = (310, 235)
    has = (310, 292)
    s.line([owner, has]); s.line([has, wallet], double=True)
    records = (485, 340)
    s.line([wallet, records]); s.line([records, entry], double=True)
    # total, disjoint specialization
    s.line([entry, spec], double=True)
    for target in (sub_buy, sub_trade, sub_top):
        s.line([spec, target])
    subset(s, 520, 478, 150); subset(s, 660, 488, 90); subset(s, 777, 478, 30)
    r1, r2, r3 = (330, 600), (660, 600), (940, 600)
    for sub, rel, ent in ((sub_buy, r1, purchase), (sub_trade, r2, sale), (sub_top, r3, admin)):
        s.line([sub, rel], double=True); s.line([rel, ent])
    for x, y, v in [(324, 262, "1"), (324, 316, "1"), (405, 328, "1"), (562, 328, "N"), (344, 567, "N"),
                    (344, 636, "1"), (674, 567, "N"), (674, 636, "1"), (954, 567, "N"), (954, 636, "1")]:
        card(s, x, y, v)
    relationship(s, *has, "CÜZDANI", 104, 42)
    relationship(s, *records, "HAREKETİ")
    relationship(s, *r1, "KAYNAK", 100, 36); relationship(s, *r2, "KAYNAK", 100, 36)
    relationship(s, *r3, "YÜKLEYEN", 108, 36)
    for (x, y, name, key) in [(150, 310, "wallet_id", True), (150, 370, "balance", False)]:
        attribute(s, wallet, x, y, name, key)
    for (x, y, name, key) in [(580, 250, "entry_id", True), (690, 225, "entry_type", False),
                              (800, 260, "amount_delta", False), (845, 320, "created_at", False)]:
        attribute(s, entry, x, y, name, key)
    circle(s, *union, "U")
    circle(s, *spec, "d")
    entity(s, *user, "KULLANICI"); entity(s, *pub, "YAYINCI")
    entity(s, *owner, "CÜZDAN SAHİBİ", 150, 36)
    entity(s, *wallet, "CÜZDAN"); entity(s, *entry, "CÜZDAN HAREKETİ", 170)
    entity(s, *sub_buy, "OYUN ALIMI HAREKETİ", 180, 36); entity(s, *sub_trade, "PAZAR HAREKETİ", 160, 36)
    entity(s, *sub_top, "DEMO YÜKLEME", 150, 36)
    entity(s, *purchase, "SATIN ALMA", 140, 36); entity(s, *sale, "PAZAR SATIŞI", 140, 36)
    entity(s, *admin, "KULLANICI (admin)", 170, 36)
    setting = (900, 100)
    for (x, y, name, key) in [(800, 40, "setting_key", True), (940, 35, "setting_value", False),
                              (1000, 160, "updated_at", False)]:
        attribute(s, setting, x, y, name, key)
    entity(s, *setting, "PLATFORM AYARI", 160)
    s.text(900, 195, "(bağımsız; ilişkisi yoktur)", 11)
    s.text(20, 710, "U = kategori (birleşim): cüzdan sahibi ya kullanıcı ya yayıncıdır. d = ayrık (disjoint); "
                    "çift çizgi = tam özelleştirme.", 11, anchor="start")
    s.save("eer-3-cuzdan.svg")


# ---------- iliskisel sema ----------
TABLES = {
    # name: (x, y, [(column, tag)])
    "users": (30, 30, [("user_id", "PK"), ("username", "UK"), ("email", "UK"), ("password_hash", ""),
                       ("login_enabled", ""), ("is_admin", ""), ("created_at", "")]),
    "publishers": (330, 30, [("publisher_id", "PK"), ("owner_user_id", "FK"), ("name", ""), ("status", ""),
                             ("created_at", "")]),
    "games": (630, 30, [("game_id", "PK"), ("publisher_id", "FK"), ("title", ""), ("description", ""),
                        ("price", ""), ("cover_url", ""), ("status", ""), ("created_at", "")]),
    "game_genres": (930, 30, [("game_id", "PK,FK"), ("genre_id", "PK,FK")]),
    "genres": (930, 140, [("genre_id", "PK"), ("name", "UK")]),
    "game_purchases": (330, 250, [("purchase_id", "PK"), ("user_id", "FK,UK1"), ("game_id", "FK,UK1"),
                                  ("price_paid", ""), ("commission_rate", ""), ("commission_amount", ""),
                                  ("publisher_payout", ""), ("purchased_at", "")]),
    "game_sessions": (30, 270, [("session_id", "PK"), ("purchase_id", "FK"), ("started_at", ""), ("ended_at", ""),
                                ("open_purchase_id", "UK,V")]),
    "item_types": (630, 280, [("item_type_id", "PK"), ("game_id", "FK,UK1"), ("name", "UK1"), ("rarity", "")]),
    "inventory_items": (930, 280, [("inventory_item_id", "PK"), ("item_type_id", "FK"), ("owner_user_id", "FK"),
                                   ("acquired_at", "")]),
    "market_listings": (930, 470, [("listing_id", "PK"), ("inventory_item_id", "FK"), ("seller_id", "FK"),
                                   ("price", ""), ("status", ""), ("commission_rate_locked", ""),
                                   ("created_at", ""), ("closed_at", ""), ("active_item_id", "UK,V")]),
    "market_trades": (630, 480, [("trade_id", "PK"), ("listing_id", "FK,UK"), ("buyer_id", "FK"),
                                 ("price_paid", ""), ("commission_rate", ""), ("commission_amount", ""),
                                 ("seller_payout", ""), ("traded_at", "")]),
    "wallets": (30, 500, [("wallet_id", "PK"), ("user_id", "FK,UK"), ("publisher_id", "FK,UK"), ("balance", "")]),
    "wallet_entries": (330, 520, [("entry_id", "PK"), ("wallet_id", "FK"), ("entry_type", ""),
                                  ("amount_delta", ""), ("market_trade_id", "FK"), ("game_purchase_id", "FK"),
                                  ("actor_user_id", "FK"), ("created_at", "")]),
    "platform_settings": (30, 680, [("setting_key", "PK"), ("setting_value", ""), ("updated_at", "")]),
}
FOREIGN_KEYS = [
    ("publishers", "owner_user_id", "users"), ("games", "publisher_id", "publishers"),
    ("game_genres", "game_id", "games"), ("game_genres", "genre_id", "genres"),
    ("game_purchases", "user_id", "users"), ("game_purchases", "game_id", "games"),
    ("game_sessions", "purchase_id", "game_purchases"), ("item_types", "game_id", "games"),
    ("inventory_items", "item_type_id", "item_types"), ("inventory_items", "owner_user_id", "users"),
    ("market_listings", "inventory_item_id", "inventory_items"), ("market_listings", "seller_id", "users"),
    ("market_trades", "listing_id", "market_listings"), ("market_trades", "buyer_id", "users"),
    ("wallets", "user_id", "users"), ("wallets", "publisher_id", "publishers"),
    ("wallet_entries", "wallet_id", "wallets"), ("wallet_entries", "market_trade_id", "market_trades"),
    ("wallet_entries", "game_purchase_id", "game_purchases"), ("wallet_entries", "actor_user_id", "users"),
]
BOX_W, ROW_H, HEAD_H = 230, 20, 26


def relational():
    s = Svg(1190, 850)
    for name, (x, y, columns) in TABLES.items():
        height = HEAD_H + ROW_H * len(columns)
        s.shapes.append(f"<rect x='{x}' y='{y}' width='{BOX_W}' height='{height}' fill='#ffffff' "
                        "stroke='#1f3a8a' stroke-width='1.4'/>")
        s.shapes.append(f"<rect x='{x}' y='{y}' width='{BOX_W}' height='{HEAD_H}' fill='#1f3a8a'/>")
        s.shapes.append(f"<text x='{x + BOX_W / 2}' y='{y + 18}' {FONT} font-size='13' font-weight='bold' "
                        f"text-anchor='middle' fill='#ffffff'>{name}</text>")
        for i, (column, tag) in enumerate(columns):
            cy = y + HEAD_H + ROW_H * i + 14
            style = "text-decoration='underline'" if "PK" in tag else ""
            s.text(x + 8, cy, column, 11.5, anchor="start", style=style)
            if tag:
                s.text(x + BOX_W - 8, cy, tag, 9.5, anchor="end")
    # Numbered reference markers keep 20 foreign keys readable without crossing lines.
    numbers = {name: i + 1 for i, name in enumerate(TABLES)}
    for table, column, target in FOREIGN_KEYS:
        x, y, columns = TABLES[table]
        row = [c for c, _ in columns].index(column)
        cx, cy = x + BOX_W + 14, y + HEAD_H + ROW_H * row + 10
        s.line([(x + BOX_W, cy), (cx - 8, cy)])
        s.shapes.append(f"<circle cx='{cx}' cy='{cy}' r='8.5' fill='#fff4d6' stroke='#92600a'/>")
        s.text(cx, cy + 3.5, str(numbers[target]), 9.5, "bold")
    for name, (x, y, _) in TABLES.items():
        s.shapes.append(f"<circle cx='{x}' cy='{y}' r='11' fill='#fff4d6' stroke='#92600a' stroke-width='1.3'/>")
        s.text(x, y + 4, str(numbers[name]), 11, "bold")
    s.text(300, 758, "Turuncu daire: tablo numarası. Bir sütunun yanındaki daire, o yabancı anahtarın başvurduğu",
           12, anchor="start")
    s.text(300, 777, "tablonun numarasıdır (başvurulan sütun o tablonun birincil anahtarıdır).", 12, anchor="start")
    s.text(300, 803, "PK = birincil anahtar (altı çizili), FK = yabancı anahtar, UK = tekil, UK1 = bileşik tekil,",
           12, anchor="start")
    s.text(300, 822, "V = VIRTUAL hesaplanan sütun.", 12, anchor="start")
    s.save("iliskisel-sema.svg")


if __name__ == "__main__":
    eer_catalog()
    eer_market()
    eer_wallet()
    relational()
    print("4 SVG yazildi:", OUT)
