#!/usr/bin/env python3
"""Q01-Q06 icin EXPLAIN ANALYZE ile indeksli (varsayilan) / IGNORE INDEX'li karsilastirma.

Yalniz stdlib + mysql CLI. DDL yok: indeks silinmez/eklenmez, yalniz optimizer ipucu kullanilir.
Kullanim: python database/benchmarks/run_benchmark.py --db-config database/scripts/synth.cnf [--runs 6] [--only Q06]
--only: yalniz o sorguyu olcer ve sonucu mevcut dosyalarin sonuna ekler.
Her varyant: 1 isinma + (runs-1) olcum; sure = EXPLAIN ANALYZE ust dugum 'actual time=..<son>' (ms).
"""
import argparse, csv, re, statistics, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "database" / "benchmarks"

# (sorgu, varyant adi, [(eski, yeni)]) - ilk varyant 'default' (degisiklik yok)
VARIANTS = [
    ("Q01", "default", []),
    ("Q01", "ignore_gp_game_idx", [("FROM game_purchases gp", "FROM game_purchases gp IGNORE INDEX (idx_game_purchases_game_date)")]),
    ("Q02", "default", []),
    ("Q02", "ignore_gp_game_idx", [("FROM game_purchases gp\n    JOIN games g        ON g.game_id = gp.game_id AND g.status = 'ACTIVE'\n    JOIN game_genres gg",
                                    "FROM game_purchases gp IGNORE INDEX (idx_game_purchases_game_date)\n    JOIN games g        ON g.game_id = gp.game_id AND g.status = 'ACTIVE'\n    JOIN game_genres gg")]),
    ("Q03", "default", []),
    ("Q03", "ignore_listing_trade_idx", [("JOIN market_listings l  ON", "JOIN market_listings l IGNORE INDEX (idx_market_listings_item) ON"),
                                         ("FROM market_trades t\n", "FROM market_trades t IGNORE INDEX (uq_market_trades_listing)\n")]),
    ("Q04", "default", []),
    ("Q04", "ignore_we_wallet_idx", [("JOIN wallet_entries we ON", "JOIN wallet_entries we IGNORE INDEX (idx_wallet_entries_wallet_date) ON")]),
    ("Q05", "default", []),
    ("Q05", "ignore_gp_game_idx", [("JOIN game_purchases gp ON", "JOIN game_purchases gp IGNORE INDEX (idx_game_purchases_game_date) ON")]),
    ("Q06", "default", []),
    ("Q06", "ignore_gp_user_idx", [("FROM game_purchases gp\n", "FROM game_purchases gp IGNORE INDEX (uq_game_purchases_user_game)\n"),
                                   ("FROM game_purchases gp2\n", "FROM game_purchases gp2 IGNORE INDEX (uq_game_purchases_user_game)\n")]),
]
# Alt sorgu her satici icin tabloyu bastan tarar; tamamlanmasi cok uzun surdugu icin bir kez ve sure siniriyla calisir.
CAPPED = {("Q06", "ignore_gp_user_idx"): 100_000}

def mysql(cnf, sql):
    r = subprocess.run(["mysql", f"--defaults-extra-file={cnf}", "--raw", "--batch", "gamehub_synth"],
                       input=sql, capture_output=True, text=True, encoding="utf-8")
    if r.returncode:
        sys.exit("mysql hatasi: " + r.stderr.strip()[:300])
    return r.stdout

def prepare(q, reps):
    txt = (ROOT / "database" / "queries" / f"{q}.sql").read_text(encoding="utf-8")
    txt = "\n".join(l for l in txt.splitlines() if not l.strip().startswith("--"))
    for old, new in reps:
        if old not in txt:
            sys.exit(f"{q}: degistirilecek metin bulunamadi: {old[:40]!r}")
        txt = txt.replace(old, new, 1)
    stm = [s.strip() for s in txt.split(";") if s.strip()]
    pre = [s for s in stm if s.upper().startswith("SET")]
    main = [s for s in stm if not s.upper().startswith("SET")][0]
    return pre, main

def top_ms(out):
    m = re.search(r"actual time=[\d.]+\.\.([\d.]+)", out)
    return float(m.group(1)) if m else None

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--db-config", required=True)
    ap.add_argument("--runs", type=int, default=6)
    ap.add_argument("--only")
    a = ap.parse_args()
    ver = mysql(a.db_config, "SELECT VERSION();").split()[-1]
    rows = []
    plans = [] if a.only else [f"MySQL {ver}; her varyant {a.runs} calistirma (1. = isinma, olcume dahil degil)\n"]
    for q, name, reps in VARIANTS:
        if a.only and q != a.only:
            continue
        pre, main_sql = prepare(q, reps)
        cap = CAPPED.get((q, name))
        if cap:
            out = mysql(a.db_config, f"SET SESSION max_execution_time={cap};\nEXPLAIN ANALYZE {main_sql};")
            rows.append([q, name, 1, "capped", top_ms(out)])
            print(f"{q} {name:26s} {cap} ms sinirinda durduruldu")
            plans.append(f"\n===== {q} / {name} ({cap} ms sinirinda durduruldu) =====\n" + out)
            continue
        times, last = [], ""
        for i in range(a.runs):
            out = mysql(a.db_config, ";\n".join(pre + ["EXPLAIN ANALYZE " + main_sql]) + ";")
            times.append(top_ms(out)); last = out
            rows.append([q, name, i + 1, "warmup" if i == 0 else "measured", times[-1]])
        meas = times[1:]
        print(f"{q} {name:26s} warmup={times[0]:8.0f} ms  median={statistics.median(meas):8.0f}  min={min(meas):8.0f}  max={max(meas):8.0f}")
        plans.append(f"\n===== {q} / {name} =====\n" + last.replace("\n", "\n"))
    mode = "a" if a.only else "w"
    with open(OUT / "timings.csv", mode, newline="") as f:
        w = csv.writer(f)
        if not a.only:
            w.writerow(["query", "variant", "run", "kind", "actual_ms"])
        w.writerows(rows)
    with open(OUT / "plans.txt", mode, encoding="utf-8") as f:
        f.write("".join(plans))

if __name__ == "__main__":
    main()
