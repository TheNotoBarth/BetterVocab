"""Build the offline ECDICT index. Only the Python standard library is needed."""
import csv
import hashlib
import re
import subprocess
import sys
from collections import Counter
from contextlib import ExitStack
from pathlib import Path
from zlib import crc32

ROOT = Path(__file__).resolve().parents[1]
REVISION = "39cfb9672c0906b63569e0453c2e6abfb9ab182a"
SHA256 = "d1ecbdf9ee2b920afb6f430ca6b6bb9f559588cf0dff86e04bd255f9390843cc"
URL = f"https://raw.githubusercontent.com/skywind3000/ECDICT/{REVISION}/ecdict.csv"
INDEX = ROOT / "build" / "dictionary" / "bettervocab"
SPACE = re.compile(r"\s+")


def prepare(source=None):
    if source is None:
        source = ROOT / "build" / "ecdict.csv"
        source.parent.mkdir(parents=True, exist_ok=True)
        if not source.exists():
            subprocess.run(["curl.exe", "-fLsS", "--retry", "2", URL, "-o", str(source)], check=True)
    if hashlib.sha256(source.read_bytes()).hexdigest() != SHA256:
        raise ValueError(f"ECDICT 校验失败，请核对 {source} 与版本 {REVISION}")
    INDEX.mkdir(parents=True, exist_ok=True)
    books, seen, counts = [], set(), Counter()
    with ExitStack() as stack:
        files = [stack.enter_context((INDEX / f"{i}.tsv").open("w", encoding="utf-8", newline="\n"))
                 for i in range(256)]
        with source.open(encoding="utf-8-sig", newline="") as stream:
            for row in csv.DictReader(stream):
                word = SPACE.sub(" ", row["word"]).strip()
                meaning = SPACE.sub(" ", row["translation"]).strip()
                key = word.lower()
                if not word or not meaning or key in seen:
                    continue
                seen.add(key)
                files[crc32(key.encode()) & 255].write(f"{word}\t{meaning}\n")
                tags = row["tag"].split()
                if row["oxford"] == "1":
                    tags.append("oxford")
                if tags:
                    rank = int(row["frq"] or row["bnc"] or 0) or int(row["bnc"] or 0) or 999999
                    books.append((rank, word, " ".join(tags)))
                    counts.update(tags)
    with (INDEX / "books.tsv").open("w", encoding="utf-8", newline="\n") as stream:
        for rank, word, tags in sorted(books):
            stream.write(f"{word}\t{rank}\t{tags}\n")
    print(f"ECDICT {len(seen):,} 条，含 {sum(' ' in w for w in seen):,} 条多词词条", dict(counts))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    prepare(Path(sys.argv[1]) if len(sys.argv) > 1 else None)
