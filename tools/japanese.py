"""Refresh the bundled JLPT word lists from an unpacked Tomoshi open database."""
import json
import sqlite3
import sys
from collections import Counter
from pathlib import Path

OUTPUT = Path(__file__).resolve().parents[1] / "resources" / "bettervocab" / "japanese.tsv"
# Use the everyday senses of あれ and ボタン for the N5 interjection and peony matches.
QUERY = """
    SELECT j.level, COALESCE(f.rank, 999999), e.data, z.data
    FROM vocab_jlpt j
    JOIN entries e ON e.id = CASE j.entry_id
        WHEN '2847612' THEN '1000580' WHEN '1182880' THEN '1123880' ELSE j.entry_id END
    JOIN zh_defs z ON z.entry_id = e.id AND z.locale = 'zh-CN'
    LEFT JOIN freq_rank f ON f.entry_id = e.id
    ORDER BY 2, e.id
"""


def headword(entry):
    reading = entry["kana"][0]["text"]
    if entry["kanji"] and "word usually written using kana alone" not in entry["senses"][0]["misc"]:
        kanji = entry["kanji"][0]
        if not {"rarely used kanji form", "search-only kanji form"}.intersection(kanji["info"]):
            return kanji["text"], reading
    return reading, reading


def extract(source):
    words = {}
    db = sqlite3.connect(source.resolve().as_uri() + "?mode=ro", uri=True)
    try:
        for level, rank, entry, chinese in db.execute(QUERY):
            key = headword(json.loads(entry))
            levels, _, meanings = words.setdefault(key, (set(), rank, {}))
            levels.add(level)
            for sense in json.loads(chinese)["senses"].values():
                for gloss in sense["glosses"]:
                    text = " ".join(gloss["text"].split())
                    if text:
                        meanings[text] = None
    finally:
        db.close()
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    counts = Counter()
    with OUTPUT.open("w", encoding="utf-8", newline="\n") as out:
        for (word, kana), (levels, rank, meanings) in words.items():
            if not word or not kana or not meanings:
                raise ValueError((word, kana))
            counts.update(levels)
            labels = " ".join(sorted(levels, reverse=True))
            out.write(f"{labels}\t{rank}\t{word}\t{kana}\t{'。'.join(meanings)}\n")
    print(f"日语 {len(words):,} 条", dict(counts))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    extract(Path(sys.argv[1]))
