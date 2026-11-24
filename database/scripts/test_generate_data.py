"""Offline invariants of the synthetic economy model (no database needed).

Run: python -m unittest database/scripts/test_generate_data.py   (from the repo root)
"""
import sys
import unittest
from collections import defaultdict
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_data as g  # noqa: E402


class ModelInvariants(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = g.build_dataset(seed=7, scale=0.02)

    def test_commission_rounding_half_up(self):
        self.assertEqual(g.commission_cents(1999, 3000), 600)  # 19.99 * 30% = 5.997 -> 6.00
        self.assertEqual(g.commission_cents(1005, 2500), 251)  # 10.05 * 25% = 2.5125 -> 2.51
        self.assertEqual(g.commission_cents(1, 5000), 1)       # 0.5 rounds up
        self.assertEqual(g.commission_cents(999, 3000), 300)   # 299.7 -> 300

    def test_reproducible_for_same_seed(self):
        self.assertEqual(g.dataset_digest(self.data), g.dataset_digest(g.build_dataset(7, 0.02)))
        self.assertNotEqual(g.dataset_digest(self.data), g.dataset_digest(g.build_dataset(8, 0.02)))

    def test_money_identities(self):
        for r in self.data["game_purchases"]:
            price, rate, comm, payout = (Decimal(x) for x in (r[3], r[4], r[5], r[6]))
            self.assertEqual(comm + payout, price)
            self.assertEqual((price * rate / 100).quantize(Decimal("0.01"), ROUND_HALF_UP), comm)
        for r in self.data["market_trades"]:
            price, rate, comm, payout = (Decimal(x) for x in (r[3], r[4], r[5], r[6]))
            self.assertEqual(comm + payout, price)
            self.assertEqual((price * rate / 100).quantize(Decimal("0.01"), ROUND_HALF_UP), comm)

    def test_ledger_reconciles_with_balances_and_legs_sum_to_zero(self):
        sums, by_source = defaultdict(Decimal), defaultdict(Decimal)
        for (_, wallet, etype, delta, trade, purchase, actor, _) in self.data["wallet_entries"]:
            d = Decimal(delta)
            sums[wallet] += d
            if etype == "DEMO_TOPUP":
                self.assertGreater(d, 0)
                self.assertEqual(actor, g.ADMIN_USER_ID)
            else:
                by_source[(etype, trade or purchase)] += d
        for (wid, _, _, balance) in self.data["wallets"]:
            self.assertEqual(Decimal(balance), sums[wid])
            self.assertGreaterEqual(Decimal(balance), 0)
        self.assertTrue(all(v == 0 for v in by_source.values()))
        self.assertEqual(len(by_source), len(self.data["game_purchases"]) + len(self.data["market_trades"]))

    def test_one_wallet_per_owner_and_system_cannot_login(self):
        users = {u[0] for u in self.data["users"]}
        self.assertEqual({w[1] for w in self.data["wallets"] if w[1]}, users)
        system = self.data["users"][0]
        self.assertEqual((system[1], system[4]), ("SYSTEM", 0))

    def test_market_rules(self):
        listings = {r[0]: r for r in self.data["market_listings"]}
        active_items = [r[1] for r in listings.values() if r[4] == "ACTIVE"]
        self.assertEqual(len(active_items), len(set(active_items)))
        owner = {r[0]: r[2] for r in self.data["inventory_items"]}
        for r in listings.values():
            if r[4] == "ACTIVE":
                self.assertEqual(r[2], owner[r[1]])
        sold = {r[0] for r in listings.values() if r[4] == "SOLD"}
        self.assertEqual(sold, {t[1] for t in self.data["market_trades"]})
        for t in self.data["market_trades"]:
            self.assertNotEqual(t[2], listings[t[1]][2])  # buyer != seller

    def test_sessions_follow_purchase_and_open_unique(self):
        purchased = {r[0]: r[7] for r in self.data["game_purchases"]}
        open_per = defaultdict(int)
        for (_, pid, started, ended) in self.data["game_sessions"]:
            self.assertGreaterEqual(started, purchased[pid])
            if ended is None:
                open_per[pid] += 1
            else:
                self.assertGreaterEqual(ended, started)
        self.assertTrue(open_per and all(v == 1 for v in open_per.values()))


if __name__ == "__main__":
    unittest.main()
