#!/usr/bin/env python3
"""GameHub reproducible synthetic data generator (TASK-015).

Standard library only. Rows are produced by a deterministic in-memory economic
model (fixed --seed) and loaded with multi-row batch INSERTs piped into the
``mysql`` command line client (no extra pip dependency).

Safety rules (enforced in code):
  * the target database name must contain "synth" (never ``gamehub`` itself);
  * the target tables must be empty - nothing is ever deleted or truncated;
  * credentials come from a MySQL option file (--db-config), never from argv.

Typical use (see database/scripts/README.md):
  python generate_data.py --db-config synth.cnf --database gamehub_synth --init-schema --scale 0.02
  python generate_data.py --db-config synth.cnf --database gamehub_synth --audit-only
  python generate_data.py --database gamehub_synth --db-config synth.cnf --scale 1.0
  python generate_data.py --dry-run --scale 1.0
"""
import argparse
import bisect
import datetime as dt
import hashlib
import math
import random
import re
import shutil
import subprocess
import sys
import time
from collections import Counter
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
SCHEMA_SQL = SCRIPT_DIR.parent / "schema.sql"
AUDIT_SQL = SCRIPT_DIR / "audit_data.sql"

START = int(dt.datetime(2025, 1, 1, tzinfo=dt.timezone.utc).timestamp())
END = int(dt.datetime(2026, 11, 20, tzinfo=dt.timezone.utc).timestamp())
SPAN = END - START
DAY = 86400

DEMO_HASH = "$2a$10$cckI33esVnSRFXZJhN6vmuNXhgGunTakhqUJxKZcJsGrAp.HE2Lwq"  # same local demo hash as demo_seed.sql
NO_LOGIN_HASH = "!SYSTEM-LOGIN-DISABLED"

GENRES = ["Action", "Adventure", "RPG", "Strategy", "Simulation", "Sports",
          "Racing", "Puzzle", "Shooter", "Horror", "Platformer", "Indie"]
ADJ = ["Ancient", "Brave", "Crimson", "Dark", "Eternal", "Frozen", "Golden", "Hidden",
       "Iron", "Jade", "Lost", "Mystic", "Neon", "Omega", "Pixel", "Quantum", "Rogue",
       "Shadow", "Turbo", "Void"]
NOUN = ["Blade", "Citadel", "Dragon", "Empire", "Forge", "Guardian", "Harvest", "Island",
        "Journey", "Kingdom", "Legend", "Mirage", "Nexus", "Odyssey", "Phantom", "Quest",
        "Realm", "Saga", "Tower", "Voyage"]
RARITY = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY"]
RARITY_W = [50, 28, 14, 6, 2]
PRICES_CENTS = [499, 799, 999, 1499, 1999, 2499, 2999, 3999, 4999, 5999]
PRICE_W = [10, 12, 18, 18, 16, 10, 7, 5, 3, 1]

BASE = dict(users=5000, publishers=100, games=500, purchases=100000, sessions=350000,
            items=60000, trades=40000, active_listings=8000, cancelled_listings=6000)

COLUMNS = {
    "users": ["user_id", "username", "email", "password_hash", "login_enabled", "is_admin", "created_at"],
    "publishers": ["publisher_id", "owner_user_id", "name", "status", "created_at"],
    "genres": ["genre_id", "name"],
    "games": ["game_id", "publisher_id", "title", "description", "price", "cover_url", "status", "created_at"],
    "game_genres": ["game_id", "genre_id"],
    "game_purchases": ["purchase_id", "user_id", "game_id", "price_paid", "commission_rate",
                       "commission_amount", "publisher_payout", "purchased_at"],
    "game_sessions": ["session_id", "purchase_id", "started_at", "ended_at"],
    "item_types": ["item_type_id", "game_id", "name", "rarity"],
    "inventory_items": ["inventory_item_id", "item_type_id", "owner_user_id", "acquired_at"],
    "market_listings": ["listing_id", "inventory_item_id", "seller_id", "price", "status",
                        "commission_rate_locked", "created_at", "closed_at"],
    "market_trades": ["trade_id", "listing_id", "buyer_id", "price_paid", "commission_rate",
                      "commission_amount", "seller_payout", "traded_at"],
    "wallets": ["wallet_id", "user_id", "publisher_id", "balance"],
    "wallet_entries": ["entry_id", "wallet_id", "entry_type", "amount_delta", "market_trade_id",
                       "game_purchase_id", "actor_user_id", "created_at"],
}
# FK-safe load order
LOAD_ORDER = ["users", "publishers", "genres", "games", "game_genres", "game_purchases",
              "game_sessions", "item_types", "inventory_items", "market_listings",
              "market_trades", "wallets", "wallet_entries"]

SYSTEM_USER_ID = 1
ADMIN_USER_ID = 2


# ----------------------------------------------------------------- helpers
def ts(epoch):
    return dt.datetime.fromtimestamp(epoch, dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S")


def money(cents):
    return f"{cents // 100}.{cents % 100:02d}"


def commission_cents(price_cents, rate_hundredths):
    """price * rate / 100 rounded HALF_UP, pure integer math (rate 30.00 -> 3000)."""
    return (price_cents * rate_hundredths + 5000) // 10000


def rate_text(rate_hundredths):
    return money(rate_hundredths)


def weighted_cum(weights):
    cum, total = [], 0.0
    for w in weights:
        total += w
        cum.append(total)
    return cum


# ----------------------------------------------------------------- model
def build_dataset(seed, scale):
    """Return {table: [row tuples]} for a consistent synthetic economy."""
    rnd = random.Random(seed)
    n_users = max(100, round(BASE["users"] * scale))
    n_pub = max(5, round(BASE["publishers"] * scale))
    n_games = max(20, round(BASE["games"] * scale))
    first_player = 3 + n_pub
    players = list(range(first_player, n_users + 1))
    pub_owner = {pid: 2 + pid for pid in range(1, n_pub + 1)}

    # ---- users
    users, created = [], {}
    for uid in range(1, n_users + 1):
        if uid <= 2:
            c = START
        elif uid < first_player:
            c = START + rnd.randint(0, int(SPAN * 0.15))
        else:
            c = START + rnd.randint(0, int(SPAN * 0.30))
        created[uid] = c
        if uid == SYSTEM_USER_ID:
            row = (uid, "SYSTEM", "system@synth.gamehub.local", NO_LOGIN_HASH, 0, 0, ts(c))
        elif uid == ADMIN_USER_ID:
            row = (uid, "admin", "admin@synth.gamehub.local", DEMO_HASH, 1, 1, ts(c))
        else:
            row = (uid, f"player{uid:05d}" if uid >= first_player else f"studio_owner{uid:03d}",
                   f"user{uid}@synth.gamehub.local", DEMO_HASH, 1, 0, ts(c))
        users.append(row)

    # ---- publishers
    publishers, pub_created = [], {}
    for pid in range(1, n_pub + 1):
        c = created[pub_owner[pid]] + rnd.randint(3600, 5 * DAY)
        pub_created[pid] = c
        publishers.append((pid, pub_owner[pid], f"Studio {pid:03d} {rnd.choice(NOUN)}",
                           "ACTIVE" if rnd.random() < 0.95 else "INACTIVE", ts(c)))

    # ---- genres, games, game_genres
    genres = [(i + 1, name) for i, name in enumerate(GENRES)]
    games, game_genres, game_created, game_price, game_pub = [], [], {}, {}, {}
    for gid in range(1, n_games + 1):
        pid = rnd.randint(1, n_pub)
        c = pub_created[pid] + rnd.randint(DAY, int(SPAN * 0.5))
        price = rnd.choices(PRICES_CENTS, PRICE_W)[0]
        game_created[gid], game_price[gid], game_pub[gid] = c, price, pid
        title = f"{rnd.choice(ADJ)} {rnd.choice(NOUN)} {gid:04d}"
        games.append((gid, pid, title, f"Synthetic catalog entry #{gid}.", money(price),
                      f"https://cdn.synth.gamehub.local/covers/{gid}.jpg",
                      "ACTIVE" if rnd.random() < 0.92 else "INACTIVE", ts(c)))
        for genre_id in rnd.sample(range(1, len(GENRES) + 1), rnd.randint(1, 3)):
            game_genres.append((gid, genre_id))

    # ---- game purchases (unique user/game), popularity skewed
    max_pairs = int(0.4 * len(players) * n_games)
    target = min(round(BASE["purchases"] * scale), max_pairs)
    game_order = list(range(1, n_games + 1))
    rnd.shuffle(game_order)
    game_cum = weighted_cum([1.0 / (i + 1) ** 0.8 for i in range(n_games)])
    user_cum = weighted_cum([1.0 + rnd.paretovariate(2.5) for _ in players])
    pairs = {}
    while len(pairs) < target:
        k = max(1000, (target - len(pairs)) * 2)
        us = rnd.choices(players, cum_weights=user_cum, k=k)
        gs = rnd.choices(game_order, cum_weights=game_cum, k=k)
        for u, g in zip(us, gs):
            if (u, g) not in pairs:
                lo = max(created[u], game_created[g]) + 3600
                pairs[(u, g)] = rnd.randint(lo, END - DAY)
                if len(pairs) >= target:
                    break
    purchase_rows = sorted(((t, u, g) for (u, g), t in pairs.items()))
    purchases, purchase_meta = [], []  # meta: (user, game, price, comm, payout, time)
    purchases_by_game = {}
    for i, (t, u, g) in enumerate(purchase_rows, start=1):
        price = game_price[g]
        rate = 2500 if t < START + SPAN * 0.3 else 3000
        comm = commission_cents(price, rate)
        purchases.append((i, u, g, money(price), rate_text(rate), money(comm), money(price - comm), ts(t)))
        purchase_meta.append((u, g, price, comm, price - comm, t))
        purchases_by_game.setdefault(g, []).append(i - 1)
    n_purch = len(purchases)

    # ---- sessions: sequential, non-overlapping per purchase; a few open ones
    n_sessions = round(BASE["sessions"] * scale)
    p_cum = weighted_cum([0.2 + rnd.random() ** 2 for _ in range(n_purch)])
    counts = Counter(rnd.choices(range(n_purch), cum_weights=p_cum, k=n_sessions))
    open_n = min(max(3, round(300 * scale)), len(counts))
    open_set = set(rnd.sample(sorted(counts), open_n))
    sess = []
    for pi, k in counts.items():
        pt = purchase_meta[pi][5]
        is_open = pi in open_set
        closed_k = k - 1 if is_open else k
        starts = sorted(rnd.randint(pt, END - DAY) for _ in range(closed_k))
        for j, s in enumerate(starts):
            dur = min(int(rnd.lognormvariate(math.log(5400), 0.9)), 6 * 3600)
            dur = max(dur, 300)
            e = s + dur
            if j + 1 < len(starts):
                e = min(e, starts[j + 1] - 1)
            sess.append((s, pi + 1, max(e, s)))
        if is_open:
            last_end = sess[-1][2] if closed_k else pt
            s = max(last_end + 1, END - rnd.randint(0, 2 * 3600))
            sess.append((s, pi + 1, None))
    sess.sort(key=lambda x: (x[0], x[1]))
    sessions = [(i, p, ts(s), ts(e) if e is not None else None)
                for i, (s, p, e) in enumerate(sess, start=1)]

    # ---- item types / inventory (seeded distribution, no loot)
    item_types, type_game = [], []
    for gid in range(1, n_games + 1):
        for k in range(3):
            tid = len(item_types) + 1
            name = f"{rnd.choice(ADJ)} {rnd.choice(NOUN)} #{k + 1}"
            item_types.append((tid, gid, name, rnd.choices(RARITY, RARITY_W)[0]))
            type_game.append(gid)
    n_items = max(200, round(BASE["items"] * scale))
    owner, avail, inv_type = [], [], []
    for _ in range(n_items):
        tid = rnd.randint(1, len(item_types))
        g = type_game[tid - 1]
        if g in purchases_by_game:
            pi = rnd.choice(purchases_by_game[g])
            o, base_t = purchase_meta[pi][0], purchase_meta[pi][5]
        else:
            o = rnd.choice(players)
            base_t = created[o] + 3600
        a = min(base_t + rnd.randint(0, 30 * DAY), END - 10 * DAY)
        owner.append(o)
        avail.append(a)
        inv_type.append(tid)
    acquired = list(avail)

    # ---- market: SOLD chains, then ACTIVE and CANCELLED listings
    n_trades = max(50, round(BASE["trades"] * scale))
    trade_times = sorted(rnd.randint(START + int(SPAN * 0.45), END - DAY) for _ in range(n_trades))
    listing_tmp = []  # (created, item_idx, seller, price, status, rate, closed, trade_tmp_idx)
    trade_tmp = []    # (time, buyer, price, comm, payout, rate)
    for t in trade_times:
        idx = None
        for _ in range(60):
            c = rnd.randrange(n_items)
            if avail[c] < t - 7200:
                idx = c
                break
        if idx is None:
            continue
        seller = owner[idx]
        buyer = rnd.choice(players)
        while buyer == seller:
            buyer = rnd.choice(players)
        price = min(max(round(rnd.lognormvariate(math.log(8), 1.0) * 100), 50), 50000)
        rate = 3000 if rnd.random() < 0.9 else 2500
        comm = commission_cents(price, rate)
        created_at = max(avail[idx] + 1, t - rnd.randint(300, 3 * DAY))
        listing_tmp.append((created_at, idx, seller, price, "SOLD", rate, t, len(trade_tmp)))
        trade_tmp.append((t, buyer, price, comm, price - comm, rate))
        owner[idx] = buyer
        avail[idx] = t
    active_items = rnd.sample(range(n_items), min(max(10, round(BASE["active_listings"] * scale)), n_items))
    active_set = set(active_items)
    for idx in active_items:
        c = rnd.randint(avail[idx] + 1, END - 3600)
        rate = 3000 if rnd.random() < 0.9 else 2500
        price = min(max(round(rnd.lognormvariate(math.log(8), 1.0) * 100), 50), 50000)
        listing_tmp.append((c, idx, owner[idx], price, "ACTIVE", rate, None, None))
    cancel_pool = [i for i in range(n_items) if i not in active_set and avail[i] < END - 10 * DAY]
    n_cancel = min(max(5, round(BASE["cancelled_listings"] * scale)), len(cancel_pool))
    for idx in rnd.sample(cancel_pool, n_cancel):
        c = rnd.randint(avail[idx] + 1, END - 10 * DAY)
        closed = c + rnd.randint(600, 5 * DAY)
        rate = 3000 if rnd.random() < 0.9 else 2500
        price = min(max(round(rnd.lognormvariate(math.log(8), 1.0) * 100), 50), 50000)
        listing_tmp.append((c, idx, owner[idx], price, "CANCELLED", rate, closed, None))
    listing_tmp.sort(key=lambda x: (x[0], x[1]))
    trade_listing = {}
    listings = []
    for i, (c, idx, seller, price, status, rate, closed, tri) in enumerate(listing_tmp, start=1):
        listings.append((i, idx + 1, seller, money(price), status, rate_text(rate), ts(c),
                         ts(closed) if closed is not None else None))
        if tri is not None:
            trade_listing[tri] = i
    trades, trade_meta = [], []
    for tri, (t, buyer, price, comm, payout, rate) in enumerate(trade_tmp):
        tid = tri + 1  # trade_tmp is already time ordered
        trades.append((tid, trade_listing[tri], buyer, money(price), rate_text(rate),
                       money(comm), money(payout), ts(t)))
        trade_meta.append((tid, trade_listing[tri], buyer, price, comm, payout, t))
    inventory = [(i + 1, inv_type[i], owner[i], ts(acquired[i])) for i in range(n_items)]

    # ---- wallets + ledger (running balance never negative; just-in-time topups)
    n_wallets_user = n_users
    pub_wallet = {pid: n_users + pid for pid in range(1, n_pub + 1)}
    listing_seller = {row[0]: row[2] for row in listings}
    events = {}  # wallet -> [(ts, delta, type, trade_id, purchase_id)]

    def add(wallet, t, delta, etype, trade_id=None, purchase_id=None):
        events.setdefault(wallet, []).append((t, delta, etype, trade_id, purchase_id))

    for i, (u, g, price, comm, payout, t) in enumerate(purchase_meta, start=1):
        add(u, t, -price, "GAME_PURCHASE", None, i)
        add(pub_wallet[game_pub[g]], t, payout, "GAME_PURCHASE", None, i)
        add(SYSTEM_USER_ID, t, comm, "GAME_PURCHASE", None, i)
    for tid, lid, buyer, price, comm, payout, t in trade_meta:
        add(buyer, t, -price, "MARKET_TRADE", tid, None)
        add(listing_seller[lid], t, payout, "MARKET_TRADE", tid, None)
        add(SYSTEM_USER_ID, t, comm, "MARKET_TRADE", tid, None)
    entries_tmp, balances = [], {}
    for w, evs in events.items():
        evs.sort(key=lambda e: (e[0], -e[1]))
        running = 0
        for (t, delta, etype, trade_id, purchase_id) in evs:
            if running + delta < 0:
                need = -(running + delta)
                top = ((need + 999) // 1000) * 1000 + rnd.choice([0, 1000, 2000, 5000])
                entries_tmp.append((t - 1, w, "DEMO_TOPUP", top, None, None, ADMIN_USER_ID))
                running += top
            running += delta
            entries_tmp.append((t, w, etype, delta, trade_id, purchase_id, None))
        balances[w] = running
    entries_tmp.sort(key=lambda e: (e[0], e[1], e[3]))
    entries = [(i, w, et, money(d) if d >= 0 else "-" + money(-d), tr, pu, ac, ts(t))
               for i, (t, w, et, d, tr, pu, ac) in enumerate(entries_tmp, start=1)]
    wallets = [(u, u, None, money(balances.get(u, 0))) for u in range(1, n_users + 1)]
    wallets += [(pub_wallet[p], None, p, money(balances.get(pub_wallet[p], 0)))
                for p in range(1, n_pub + 1)]

    return {"users": users, "publishers": publishers, "genres": genres, "games": games,
            "game_genres": game_genres, "game_purchases": purchases, "game_sessions": sessions,
            "item_types": item_types, "inventory_items": inventory, "market_listings": listings,
            "market_trades": trades, "wallets": wallets, "wallet_entries": entries}


def dataset_digest(data):
    h = hashlib.sha256()
    for table in LOAD_ORDER:
        h.update(table.encode())
        for row in data[table]:
            h.update(repr(row).encode())
    return h.hexdigest()


# ----------------------------------------------------------------- MySQL I/O
def sql_value(v):
    if v is None:
        return "NULL"
    if isinstance(v, int):
        return str(v)
    return "'" + str(v).replace("\\", "\\\\").replace("'", "''") + "'"


def mysql_cmd(args, extra=()):
    exe = args.mysql_bin or shutil.which("mysql")
    if not exe:
        sys.exit("mysql client not found; pass --mysql-bin")
    return [exe, f"--defaults-extra-file={args.db_config}", "--default-character-set=utf8mb4",
            "--max-allowed-packet=256M", *extra, args.database]


def run_mysql(args, sql, extra=("--batch",), check=True):
    p = subprocess.run(mysql_cmd(args, extra), input=sql, capture_output=True, text=True, encoding="utf-8")
    if check and p.returncode != 0:
        sys.exit(f"mysql failed: {p.stderr.strip()}")
    return p


def load_table(args, table, rows):
    cols = COLUMNS[table]
    head = f"INSERT INTO {table} ({','.join(cols)}) VALUES "
    proc = subprocess.Popen(mysql_cmd(args), stdin=subprocess.PIPE, text=True, encoding="utf-8",
                            stderr=subprocess.PIPE)
    out = proc.stdin
    out.write("SET autocommit=0; SET foreign_key_checks=1; SET unique_checks=1;\n")
    bs = args.batch_size
    for i in range(0, len(rows), bs):
        chunk = rows[i:i + bs]
        out.write(head + ",".join("(" + ",".join(sql_value(v) for v in r) + ")" for r in chunk) + ";\n")
    out.write("COMMIT;\n")
    out.close()
    err = proc.stderr.read()
    if proc.wait() != 0:
        sys.exit(f"load of {table} failed: {err.strip()}")


def check_target(args):
    if "synth" not in args.database.lower():
        sys.exit(f"refusing to run: database '{args.database}' must contain 'synth'")
    if not args.db_config:
        sys.exit("--db-config is required")
    db = run_mysql(args, "SELECT DATABASE();", ("--batch", "--skip-column-names")).stdout.strip()
    if db != args.database:
        sys.exit(f"connected to '{db}', expected '{args.database}'")


def init_schema(args):
    text = SCHEMA_SQL.read_text(encoding="utf-8")
    text = re.sub(r"CREATE DATABASE IF NOT EXISTS gamehub[^;]*;", "", text)
    text = re.sub(r"^USE gamehub;", "", text, flags=re.M)
    text = re.sub(r"^SELECT [^;]*;", "", text, flags=re.M | re.S)
    run_mysql(args, text)
    print(f"schema applied to {args.database}")


def ensure_empty(args):
    for t in ("users", "wallets", "game_purchases"):
        n = run_mysql(args, f"SELECT COUNT(*) FROM {t};", ("--batch", "--skip-column-names")).stdout.strip()
        if n != "0":
            sys.exit(f"refusing to load: {t} already has {n} rows (the generator never deletes data)")


NEGATIVE_CHECKS = [
    ("duplicate (user_id, game_id) purchase", 1062,
     "INSERT INTO game_purchases (user_id,game_id,price_paid,commission_rate,commission_amount,publisher_payout)"
     " SELECT user_id,game_id,1.00,30.00,0.30,0.70 FROM game_purchases LIMIT 1"),
    ("purchase money identity violated", 3819,
     "INSERT INTO game_purchases (user_id,game_id,price_paid,commission_rate,commission_amount,publisher_payout)"
     " VALUES (1,1,10.00,30.00,3.00,6.00)"),
    ("orphan purchase user (FK)", 1452,
     "INSERT INTO game_purchases (user_id,game_id,price_paid,commission_rate,commission_amount,publisher_payout)"
     " VALUES (999999999,1,10.00,30.00,3.00,7.00)"),
    ("negative wallet balance", 3819, "UPDATE wallets SET balance=-1.00 WHERE wallet_id=1"),
    ("wallet owned by both user and publisher", 3819,
     "INSERT INTO wallets (user_id,publisher_id,balance) VALUES (1,1,0.00)"),
    ("second ACTIVE listing for one item", 1062,
     "INSERT INTO market_listings (inventory_item_id,seller_id,price,status,commission_rate_locked)"
     " SELECT inventory_item_id,seller_id,1.00,'ACTIVE',30.00 FROM market_listings WHERE status='ACTIVE' LIMIT 1"),
    ("second trade for one listing", 1062,
     "INSERT INTO market_trades (listing_id,buyer_id,price_paid,commission_rate,commission_amount,seller_payout)"
     " SELECT listing_id,buyer_id,1.00,30.00,0.30,0.70 FROM market_trades LIMIT 1"),
    ("second open session for one purchase", 1062,
     "INSERT INTO game_sessions (purchase_id,started_at,ended_at)"
     " SELECT purchase_id,NOW(6),NULL FROM game_sessions WHERE ended_at IS NULL LIMIT 1"),
    ("session ends before it starts", 3819,
     "INSERT INTO game_sessions (purchase_id,started_at,ended_at) VALUES (1,'2026-01-02 00:00:00','2026-01-01 00:00:00')"),
    ("DEMO_TOPUP without actor", 3819,
     "INSERT INTO wallet_entries (wallet_id,entry_type,amount_delta) VALUES (1,'DEMO_TOPUP',1.00)"),
]


def run_negative_checks(args):
    ok = True
    print("\n== negative constraint checks (each statement must be rejected) ==")
    for name, errno, stmt in NEGATIVE_CHECKS:
        p = run_mysql(args, f"START TRANSACTION; {stmt}; ROLLBACK;", ("--batch",), check=False)
        hit = p.returncode != 0 and f"ERROR {errno}" in p.stderr
        ok &= hit
        print(f"{'REJECTED' if hit else 'NOT REJECTED'}  {name}  (expected errno {errno})"
              + ("" if hit else f"  stderr={p.stderr.strip()[:120]}"))
    run_mysql(args, "ROLLBACK;", check=False)
    return ok


def run_audit(args):
    out = run_mysql(args, AUDIT_SQL.read_text(encoding="utf-8")).stdout
    section, failed = None, []
    print("\n== audit report ==")
    for line in out.splitlines():
        parts = line.split("\t")
        if len(parts) != 2:
            continue
        if parts[0] in ("table_name", "check_name", "requirement"):
            section = parts[0]
            print(f"\n[{section}] {parts[1]}")
            continue
        print(f"{parts[0]:<48} {parts[1]}")
        if section == "check_name" and parts[1] != "0":
            failed.append(parts[0])
        if section == "requirement" and parts[1] != "OK":
            failed.append(parts[0])
    ok = not failed
    print("\nAUDIT:", "PASSED" if ok else "FAILED " + ", ".join(failed))
    return ok


# ----------------------------------------------------------------- main
def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--seed", type=int, default=372)
    ap.add_argument("--scale", type=float, default=1.0, help="1.0 = ~350k sessions, ~100k purchases, ~450k ledger rows")
    ap.add_argument("--batch-size", type=int, default=2000, help="rows per multi-row INSERT")
    ap.add_argument("--db-config", help="MySQL option file ([client] host/user/password)")
    ap.add_argument("--database", default="gamehub_synth", help="target schema; name must contain 'synth'")
    ap.add_argument("--mysql-bin", help="path to the mysql client")
    ap.add_argument("--dry-run", action="store_true", help="build the dataset and print counts; no DB access")
    ap.add_argument("--init-schema", action="store_true", help="apply database/schema.sql to the (empty, synth) database first")
    ap.add_argument("--audit-only", action="store_true", help="skip generation, only audit + negative checks")
    ap.add_argument("--skip-audit", action="store_true")
    args = ap.parse_args()

    if args.dry_run:
        t0 = time.time()
        data = build_dataset(args.seed, args.scale)
        for t in LOAD_ORDER:
            print(f"{t:<18}{len(data[t]):>10}")
        print(f"digest {dataset_digest(data)}  (seed={args.seed}, scale={args.scale}, {time.time() - t0:.1f}s)")
        return
    check_target(args)
    if args.audit_only:
        sys.exit(0 if (run_audit(args) & run_negative_checks(args)) else 1)
    if args.init_schema:
        init_schema(args)
    ensure_empty(args)
    version = run_mysql(args, "SELECT VERSION();", ("--batch", "--skip-column-names")).stdout.strip()
    t0 = time.time()
    data = build_dataset(args.seed, args.scale)
    print(f"MySQL {version}; seed={args.seed} scale={args.scale} batch={args.batch_size}; "
          f"model built in {time.time() - t0:.1f}s; digest {dataset_digest(data)}")
    total = 0
    for t in LOAD_ORDER:
        s = time.time()
        load_table(args, t, data[t])
        total += len(data[t])
        print(f"loaded {t:<18}{len(data[t]):>9} rows in {time.time() - s:6.1f}s")
    print(f"total {total} rows, wall {time.time() - t0:.1f}s")
    if not args.skip_audit:
        ok = run_audit(args) & run_negative_checks(args)
        sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
