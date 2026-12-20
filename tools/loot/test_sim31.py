"""Run from the project root with python -B tools/loot/test_sim31.py."""
import math
import random
import unittest

from sim31 import (LootEngine, Progress, assess, pack_grid, progression, quantiles,
                   report, tokens_at, wilson95)


class Sim31Test(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.eng = LootEngine()

    def test_locked_room_profiles(self):
        self.assertEqual(set(self.eng.red_routes), {"r00", "r04", "r17", "r32"})
        self.assertEqual([f for f, _ in self.eng.red_routes["r32"]],
                         ["server", "server", "instrument", "strongbox"])
        self.assertEqual(len(self.eng.red_routes["r00"]), 6)
        self.assertNotIn("locker13", [f for f, _ in self.eng.red_routes["r04"]])
        with self.assertRaises(ValueError):
            self.eng.open_sites({"r00": ["strongbox"]})

    def test_empty_pool_and_award_items_stay_out_of_global_fallback(self):
        for family in ("loose_hi", "express"):
            pool = self.eng.candidates(family, "KEYCARD", 4)
            self.assertTrue(pool)
            self.assertNotIn("pass_locker13_beacon", [i["key"] for i in pool])
        self.assertTrue(all(it["pools"] and "milestone_only" not in it["flags"]
                            for items in self.eng.by_tier.values() for it in items))

    def test_token_curve_and_generated_value(self):
        self.assertEqual([tokens_at(q) for q in (0, .5, 1)], [10_000, 2_615_123, 100_000_000])
        self.assertEqual(sum(tokens_at((j+.5)/10000) >= 90_000_000 for j in range(10000)), 100)
        rng = random.Random(10)
        cards = [i for _ in range(100) for i in self.eng.roll_container(rng, "server")
                 if "apiToken" in i["flags"]]
        self.assertGreater(len(cards), 1)
        for card in cards:
            n = card["tokens"]
            self.assertEqual(card["legacyId"], 280 + (n >= 9e6) + (n >= 20e6) + (n >= 45e6))
            self.assertEqual(card["price"], max(1, (65*n + 2_000_000)//4_000_000))

    def test_legacy_appraisal(self):
        self.assertEqual(self.eng.legacy_prices, {
            "pass_no_run": 450, "pass_parcel_code": 46, "part_campus_gpu": 3620,
        })
        rng = random.Random(44)
        seen = set()
        for _ in range(100):
            for family in ("wardrobe", "server", "express"):
                for item in self.eng.roll_container(rng, family):
                    if item["key"] in self.eng.legacy_prices:
                        seen.add(item["key"])
                        self.assertEqual(item["price"], self.eng.legacy_prices[item["key"]])
        self.assertEqual(seen, set(self.eng.legacy_prices))

    def test_specific_favorite_and_last_copy(self):
        state = Progress(self.eng)
        prop = self.eng.items_by_key["c026_aero_propeller"]
        state.deposit(prop)
        self.assertEqual(sum(state.credit.values()), 0)
        state.deposit(prop)
        self.assertEqual(state.copies[prop["key"]], 1)
        self.assertEqual(state.credit[1], 2 * prop["price"])

    def test_seller_rank_and_spent_credits(self):
        state = Progress(self.eng)
        state.rep[7], state.credit[7] = 150, 5000
        state.exchange(1)
        self.assertFalse(state.first_card)  # No multi-use keycards in this shop.
        state.rep[4], state.credit[4] = 40, 3500
        state.exchange(2)
        self.assertEqual(state.first_card, {"purple": 2})
        self.assertEqual(state.credit[4], 2780)
        state.credit[4] += 720
        state.exchange(3)
        self.assertEqual(state.first_card, {"purple": 2, "red": 3})
        self.assertEqual(state.credit[4], 0)

    def test_rotation_and_raid_only(self):
        items = [self.eng.items_by_key[k] for k in ("pass_campus_card", "c117_zero_bell")]
        packed, price = pack_grid(items, 3, 2)
        self.assertEqual(packed, [items[1]])
        self.assertEqual(price, items[1]["price"])
        self.assertEqual(pack_grid(items, 2, 2), ([], 0))

    def test_report_and_replay(self):
        self.assertEqual(report(10, 2), report(10, 2))
        self.assertEqual(assess(4.85, 5, 8), "低于目标")
        self.assertEqual(assess(5, 5, 8), "落在目标内")
        lo, hi = wilson95(4.85, 10000)
        self.assertTrue(lo < 4.85 < 5 < hi)
        self.assertEqual(quantiles([2, 4, math.inf]), "2 | 4 | >100")
        counts, cards = progression(self.eng, 4)
        self.assertEqual(len(cards["red"]), 4)
        self.assertTrue(all(a <= b for a, b in zip(counts[5], counts[100])))


if __name__ == "__main__":
    unittest.main()
