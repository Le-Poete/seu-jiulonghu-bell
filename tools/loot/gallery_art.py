"""Original, 16 px campus collectibles and access cards.

Run with Python 3.12 + Pillow.  --check is read-only, --preview FILE writes a
contact sheet.  The matrices below are the source of every pixel of the icons.
"""
import argparse
import json
from pathlib import Path

from PIL import Image, ImageColor, ImageDraw, ImageFont

RES = Path(__file__).resolve().parents[2] / "res"
ASSETS = RES / "assets/seuraid"
PALETTE = {
    "K": "131B30", "N": "20385A", "B": "18558D", "b": "2486C0",
    "A": "77C7EA", "T": "9BF3EE", "U": "D6F4FC", "X": "FFFFFF",
    "Q": "101526", "q": "30384B", "S": "5A7089", "s": "8EA8B9",
    "L": "BDCFCF", "W": "FFFAE6", "I": "E8DCB8", "i": "BBA77F",
    "M": "603A32", "m": "874534", "C": "BE712F", "G": "EBAD3C",
    "Y": "FFDB68", "Z": "FFF4B5", "O": "FF812D", "o": "DE4F1F",
    "r": "962B48", "R": "E94252", "P": "FF7894", "p": "FFBED1",
    "H": "FFDFC9", "h": "FF9961", "F": "155962", "f": "15896D",
    "V": "74D883", "v": "CFFC89", "D": "4B3983", "d": "7B54C8",
    "J": "AC85EB", "j": "E9CDFF",
}


def stamp(icon, rows, x=0, y=0, palette=PALETTE):
    """Overlay a matrix of palette indices, leaving dots transparent."""
    for dy, row in enumerate(rows.strip().split()):
        if x + len(row) > 16 or y + dy >= 16:
            raise ValueError(f"Out of bounds at row {dy}: {row}")
        for dx, char in enumerate(row):
            if char != ".":
                icon.putpixel((x + dx, y + dy), ImageColor.getrgb("#" + palette[char]))


# Garden pins. Gold foil along the upper left bevel, warm copper on the reverse.
ART = {
    "c002_peach_badge": """
......KKKK......
....KKGYYGKK....
...KYZZZZZYCK...
..KYZBWWWWBGCK..
.KGZBKXWWXKNCCK.
.KWBWWKppKWWBCK.
KYZKXWpPPpWXKNGK
KYGKWpPYYPpWKBGK
KGbBKPYZZYPKBNCK
KGAAKpPYYPpKBNCK
.KGKWWpPPpWWKCK.
.KCYWWpKKpWWCCK.
..KCGKNBBNKCCK..
...KCGGGGGCCK...
....KKCCCCKK....
......KKKK......
""",
    "c003_orange_badge": """
.........KKKKK..
....KKK.KVVvfK..
...KFVVKfVVfK...
...KKffKFFKK.K..
..KYGGGGGYZZYGK.
.KZWWYZZZZYYYCK.
.KWYOWOOOWOOOCK.
KZYhhWOOhWYOGCK.
KYWOhhWOWYOGGKK.
KYWWYYWWZZWWK...
KGhOOGYWIYOOCK..
.KGOOYWOCWOoCK..
.KCGGWoooWCCK...
..KCGIYYYCCK....
...KKCCCCKK.....
.....KKKK.......
""",
    "c004_orchid_badge": """
.........KK.....
.....KK.KYZK....
....KYZKYAjK..K.
...KZJJJjjK.KYGK
...KAjjWDKKYATK.
.KKKdJWYjdJAAGK.
KZjjJYZYJdDDGK..
.KGJJdYpJAGKK...
..KKKJjJdKK..KK.
.KYAKKdGKK.KYAK.
.KGAAKKGKKYAAGK.
..KGAABGKABBGK..
...KKGbGbNGKK...
.....KKGCKK.....
......KCK.......
.......K........
""",
}

# Each print has a 12 x 11 photo window. The lower margin holds the sticker.
PRINT = """
.KKKKKKKKKKKKKK.
KXWWWWWWWWWWWWIK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KW............IK
KWWWWWWWWWWWWWIK
KIIIIIIIIIIIIIIK
.KKKKKKKKKKKKKK.
"""

PHOTOS = {
    "c009_cat_peach_black": ("""
NNNBBBBNZYBN
NBKBBBBBYKBN
NKqKAAAAKqKB
NKPKKKKKKPKB
BKQQqQQqQQKB
BQQQQQQQQQQB
NQvVQQQQVvQN
NQQQQpQQQQQN
KiIqqKKqqIiK
BGKCKCKCKCGN
NKCKCKCKCKKN
""", "PppP .PP."),
    "c010_cat_rain_calico": ("""
KKKNNNNNNNKK
SSSssssssSSS
SAKAAAAAAKAs
AKmKAAUAKqKA
AKPMKKKKqPKU
AKhhWWWWWqKA
KhhWWWWWqqqK
KhhKKWWKKqqK
KWWWWhWWWWWK
UKWWWMWWWWKA
ABKKWWWWKKBU
""", ".bAA.b bKbbAB .bb..b"),
    "c011_cat_lawn_cow": ("""
UAUAAAAAWZZW
AAAUUAAAAWWA
VKKVVVKKVVKK
VKqKVKqKVKqK
fKpKKKpKFKqK
KqqqWWWqKKWK
KqqWWWWqKKWK
KqYKWWKYKKqK
KWWWPWWWKqqK
fKWWKWWKqqKF
vfKKKKKqqKFv
""", "f..V .Vf."),
}

ART.update({
    "c024_astro_pendant": """
......KKKK......
.....KYYYGK.....
.....KG..CK.....
....KKGYYGKK....
..KKYZZWWZYCKK..
.KYZBGGBBNBGGGK.
.KYBbKYYNNGGNCK.
KZBBbKYBGGBBNNGK
KGBKGGZXYYYGBBGK
KGbBGGZZYKKANBCK
KGNGGNYBNGGNNNCK
.KYGNNYBNbKNBGK.
.KGGBNGGNNBGCCK.
..KKGYGGGGGCKK..
....KKCCCCKK....
......KKKK......
""",
    "c025_mystery_loupe": """
....KKKKK.......
..KKYZZYGKK.....
.KYZYCCCCYGK....
.KYCBTTUABGK....
KYCbXXUAAABCK...
KZBXXTAAAAbGK...
KZBXTAAAbbbGK...
KGBAAAbbbBbGK...
KGCbAbbBBbBCK...
.KGCbABbbBCGK...
.KCGCCBBBCKGCK..
..KKCGYYGCKGBBK.
....KKKKK.KBAKNK
...........KNBGK
............KGCK
.............KK.
""",
    "c026_aero_propeller": """
............KKK.
..........KKZYGK
.........KYZGCGK
........KYGCGCK.
.......KYGCGCCK.
.......KGCGCCK..
......KKCCMKK...
.....KYGGBK.....
.....KGBbGK.....
...KKMCGGKK.....
..KCCGCKK.......
.KCCGCGK........
.KCGCGK.........
KGCGYK..........
KGYKK...........
.KK.............
""",
    "c040_rc_glider": """
............KKK.
...........KXWIK
..........KWbKIK
..KK.....KWbBIK.
.KbbKK..KWbBIK..
.KYGGIKKWWBIK...
..KWWWXXWBIK....
...KIUWWXWK.....
....KbbUXWK.....
....KBAUWIWK....
..KKKAWIIKIWK...
.KbUWWIK..KIGK..
.KYbIIWK...KGK..
..KBIKWK....KK..
..KK.KIK........
......K.........
""",
    "c047_pcb_ruler": """
...........K....
..........KYK...
.........KNNYK..
........KYNNNGK.
.......KNNGNNNGK
......KYNNNNGYCK
.....KNNGNNNGCK.
....KYNNNNNGCK..
...KNNGNNYYCK...
..KYNNNNNYCK....
.KNNGNNGYCK.....
KYNNNNNGCK......
.KNZNNGCK.......
..KNNGCK........
...KGCK.........
....KK..........
""",
    "c048_gyro_fidget": """
......KKKK......
....KKYZZGKK....
...KYCKKKKGGK...
..KGK..KLKKCGK..
.KGK..KXLK.KCGK.
.KGKKKISK.KKKGK.
KZGKssWWIISKKYGK
KGIIKGYXXZCKLIGK
KLSK.CYWWGKKSSIK
KGGKKKCGGCKKKGSK
.KGKKSSKWIKSSGK.
.KCGK..KLK.KGCK.
..KCGKKKSKKGCK..
...KKCGGGCCKK...
.....KLSLsK.....
....KKKKKKKK....
""",
    "c051_diy_handheld": """
...KKKKKKKKKK...
..KjjjjjjjJddK..
..KJKKKKKKKKJK..
..KJKTVTVTVKJK..
..KdKpWpWpWKJK..
..KDKBfBfBfKdK..
..KJKKKKKKKKdK..
..KdJJJJJJddDK..
..KJJKJdfGdRDK..
..KdKKKJFfRdDK..
..KdJKJJVJJdDK..
..KdfVdDjdDdDK..
..KJdFFJJdDDK...
..KdddJJdDDK....
...KKKKKKKK.....
................
""",
    "c053_mini_tesla": """
.........T....A.
..A.....b....b..
...b..TKKKKb..T.
..b.KKXWWWLKKb..
A..KXWWLLLsSSK..
.b..KKssssSKK...
..T...KLLK...bA.
.....KhOooK...b.
.....KmCCmK.....
.....KhOooK.....
.....KmCCmK.....
....KKhOooKK....
..KKAABGGBAAKK..
.KBGNBBBBNVRNSK.
.KNNNKKKNNNNNKK.
..KKK...KKKKK...
""",
    "c054_nixie_clock": """
................
...KKK....KKK...
..KUIIK..KUIIK..
.KWmOOmKKWmOOmK.
.KsmZmMKKsYZZmK.
.KsYZmMKKsmMZmK.
.KsmZmMKKsYYZmK.
.KsmZmMKKsmMZmK.
.KmZZYmKKmYZZmK.
.KSmmmMKKSmomMK.
.KSSSSSKKSSSSSK.
KYYCCCCCCCCCCCCK
KmmMmmMMmmMMmMmK
KMmmMMmMmMMmmMMK
.KKKKKKKKKKKKKK.
................
""",
    "c059_survey_drone": """
....KK....KK....
...KhK....KhK...
..KSK......KSK..
.KOCK......KCOK.
KoKKSK....KSKKoK
KK..KSKKKKSK..KK
.....KssssK.....
.....KqOOqK.....
.....KSXASK.....
.....KqBBqK.....
KK..KSKKKKSK..KK
KoKKSK....KSKKoK
.KOCK......KCOK.
..KSK......KSK..
...KhK....KhK...
....KK....KK....
""",
    "pass_locker13_beacon": """
..A..........A..
.A..T......T..A.
A..b...YY...b..A
T.b...YZZY...b.T
A..b...GG...b..A
.A..T.KGGK.T..A.
..A.KKYYYYKK.A..
...KZBBNNBBYK...
...KGAANAAAGK...
...KGBANNNAGK...
...KGBANAAAGK...
...KGBANNNAGK...
...KGAANAAAGK...
..KYGGGGGGGGYK..
..KBNBBYYBBNBK..
...KKKKKKKKKK...
""",
})

# Seven-pixel pictograms in room order. Dark ink for the marks to keep them
# readable on the lighter card face at the native Minecraft GUI resolution.
SIGNS = {
    "key_closed_stack_red": """
.##.##.
#.###.#
#..#..#
#..#..#
#..#..#
#######
...#...
""",
    "key_supercomp_red": """
..#.#..
.#####.
##...##
.#.#.#.
##...##
.#####.
..#.#..
""",
    "key_jtb_vip_red": """
....###
..#####
..#...#
..#...#
..#.###
###.###
###....
""",
    "key_jizhong_red": """
.###...
.######
.#....#
.#.##.#
.#....#
.#.##.#
.######
""",
    "key_clinic_gold": """
..###..
..###..
#######
#######
#######
..###..
..###..
""",
    "key_cleanroom_gold": """
.#####.
..#.#..
..#.#..
.#...#.
.#.###.
#######
.#####.
""",
    "key_champion_gold": """
.#####.
#######
#.###.#
.#####.
...#...
...#...
.#####.
""",
    "key_zhongshan_gold": """
.....##
..#..##
.###...
.#.#.#.
##.####
#...#.#
#######
""",
    "key_coldroom_purple": """
#..#..#
.#.#.#.
..###..
#######
..###..
.#.#.#.
#..#..#
""",
    "key_clubvault_purple": """
.###...
.#####.
.######
.####..
.#.....
.#.....
###....
""",
}

CARD = """
................
................
.KKKKKKKKKKKKKK.
KXWWWWWWWW+++=-K
KWiiiiiiii=---=K
KWiiiiiiii=+++iK
KWiiiiiiii=ZYG+K
KWiiiiiiii=GCG+K
KWiiiiiiii=YGG+K
KWiiiiiiii++++=K
KWiiiiiiii+++=-K
K++++++++++==--K
K==============K
.KKKKKKKKKKKKKK.
................
................
"""
DYES = {
    # ivory tint, highlight, midtone, stripe, ink
    "red":    ("FFD3BD", "FF715A", "D62744", "871B38", "941330"),
    "gold":   ("FFF2A5", "FFCB47", "D88B11", "955016", "804013"),
    "purple": ("E5D5FF", "B083ED", "7252CF", "462970", "4C2487"),
}


def sprite(item):
    key = item["key"]
    icon = Image.new("RGBA", (16, 16))
    if key in PHOTOS:
        photo, sticker = PHOTOS[key]
        stamp(icon, PRINT)
        stamp(icon, photo, 2, 2)
        stamp(icon, sticker, 8, 12)
    elif key in SIGNS:
        extra = item["extra"]
        palette = PALETTE | dict(zip("i+=-#", DYES[extra["cardTier"]]))
        stamp(icon, CARD, palette=palette)
        stamp(icon, SIGNS[key], 2, 4, palette)
        stamp(icon, "W." * extra["maxUses"], 2, 12)
    else:
        stamp(icon, ART[key])
    return icon


def write_or_check(key, icon, check):
    relative = f"item/gallery/{key}"
    model = f"seuraid:{relative}"
    files = {
        ASSETS / f"items/gallery/{key}.json": {
            "model": {"type": "minecraft:model", "model": model}
        },
        ASSETS / f"models/{relative}.json": {
            "parent": "minecraft:item/generated", "textures": {"layer0": model}
        },
    }
    texture = ASSETS / f"textures/{relative}.png"
    if check:
        for path, data in files.items():
            if json.loads(path.read_text(encoding="utf-8")) != data:
                raise ValueError(f"Mismatched model definition: {path}")
        with Image.open(texture) as actual:
            if (actual.mode != "RGBA" or actual.size != icon.size
                    or actual.tobytes() != icon.tobytes()):
                raise ValueError(f"Mismatched sprite: {texture}")
    else:
        for path, data in files.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
        texture.parent.mkdir(parents=True, exist_ok=True)
        icon.save(texture)


def preview(entries, output):
    def font(size, bold=False):
        preferred = ("msyhbd.ttc", "NotoSansCJK-Bold.ttc") if bold else (
            "msyh.ttc", "NotoSansCJK-Regular.ttc")
        for name in preferred:
            try:
                return ImageFont.truetype(name, size=size)
            except OSError:
                pass
        raise OSError("Preview requires Microsoft YaHei or Noto Sans CJK")

    blue, gold, ivory = "#11365D", "#F5BB50", "#FFF9EC"
    sheet = Image.new("RGB", (1840, 940), ivory)
    draw = ImageDraw.Draw(sheet)
    draw.rectangle((0, 0, 1839, 134), fill=blue)
    draw.rectangle((0, 135, 1839, 139), fill=gold)
    draw.rectangle((0, 682, 1839, 939), fill=blue)
    crest = Image.new("RGBA", (16, 16))
    stamp(crest, """
.......Y........
......YYY.......
.....YYYYY......
....GYYYYYG.....
...GYYYYYYYG....
....WWWWWWW.....
....WBBWBBW.....
....WWWWWWW.....
....WWBBBWW.....
...WIWBBBWIW....
...WIIIIIIIIW...
..WWWWWWWWWWW...
.WNWBNWBNWBNWW..
.WNWBNWBNWBNWW..
WWWWWWWWWWWWWWW.
YYYYYYYYYYYYYYY.
""")
    crest = crest.resize((80, 80), Image.Resampling.NEAREST)
    sheet.paste(crest, (52, 27), crest)
    draw.text((157, 64), "九龙湖 · 铃响之前", fill=ivory, font=font(46, True), anchor="lm")
    draw.text((1784, 64), "典藏道具   3.1", fill=gold, font=font(34, True), anchor="rm")
    draw.line((61, 410, 1778, 410), fill="#E1D9C6", width=2)
    short = {
        "c025_mystery_loupe": "推理社黄铜放大镜",
        "c026_aero_propeller": "航模社螺旋桨胸针",
        "c040_rc_glider": "木骨遥控滑翔机",
        "c047_pcb_ruler": "镀金电路板纪念尺",
        "c048_gyro_fidget": "微型陀螺仪摆件",
        "c054_nixie_clock": "辉光管桌面小钟",
        "c059_survey_drone": "四旋翼测绘无人机",
    }
    for index, (item, icon) in enumerate(entries):
        access = item["domain"] == "KEYCARD"
        if access:
            x, y, scale = 120 + (index - 16) * 160, 782, 8
        else:
            x, y, scale = 150 + (index % 8) * 220, 251 + index // 8 * 270, 9
        zoom = icon.resize((16 * scale, 16 * scale), Image.Resampling.NEAREST)
        sheet.paste(zoom, (x - scale * 8, y - scale * 8), zoom)
        label = short.get(item["key"], item["name"].split(" · ")[-1])
        size = 18 if access else 20
        while font(size).getlength(label) > (150 if access else 207):
            size -= 1
        draw.text((x, y + 93 if access else y + 106), label, fill=ivory if access else blue,
                  font=font(size), anchor="mm")
    sheet.save(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--preview", type=Path)
    args = parser.parse_args()
    items = json.loads((RES / "catalog.json").read_text(encoding="utf-8"))["items"]
    selected = [
        item for item in items
        if (item["domain"] == "COLLECTIBLE" and item["legacyId"] is None)
        or (item["domain"] == "KEYCARD" and (
            item["legacyId"] is None or item.get("extra", {}).get("maxUses", 0) > 1))
    ]
    keys = set(ART) | set(PHOTOS) | set(SIGNS)
    missing = {item["key"] for item in selected} ^ keys
    if missing or len(keys) != len(selected):
        raise ValueError(f"Catalog keys changed: {missing}")
    rooms = json.loads((RES / "keycard_rooms.json").read_text(encoding="utf-8"))["rooms"]
    by_key = {item["key"]: item for item in selected}
    for room in rooms:
        key = room["keycardKey"]
        extra = by_key[key]["extra"]
        if key not in SIGNS or any(extra[field] != room[field]
                                   for field in ("maxUses", "cardTier", "roomId")):
            raise ValueError(f"Card does not match room: {key}")
    entries = [(item, sprite(item)) for item in selected]
    if len({icon.tobytes() for _, icon in entries}) != len(entries):
        raise ValueError("Duplicate gallery sprite")
    for item, icon in entries:
        write_or_check(item["key"], icon, args.check)
    if args.preview:
        preview(entries, args.preview)
    print("Checked" if args.check else "Generated", len(entries), "gallery sprites and models")


if __name__ == "__main__":
    main()
