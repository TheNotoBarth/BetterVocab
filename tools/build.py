"""python -X utf8 tools/build.py --test [--game "D:\...\SlayTheSpire"]"""
import argparse
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path
from dictionary import INDEX, ROOT, prepare


def steam_game():
    import winreg
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, r"Software\Valve\Steam") as key:
        steam = Path(winreg.QueryValueEx(key, "SteamPath")[0])
    vdf = (steam / "steamapps/libraryfolders.vdf").read_text(encoding="utf-8")
    for root in re.findall(r'"path"\s+"([^"]+)"', vdf):
        game = Path(root.replace("\\\\", "\\")) / "steamapps/common/SlayTheSpire"
        if (game / "desktop-1.0.jar").exists():
            return game
    raise FileNotFoundError("请用 --game 指定 SlayTheSpire 目录")


def classpath(game):
    workshop = game.parents[1] / "workshop/content/646570"
    files = [game / "desktop-1.0.jar"]
    for item, name in [("1605060445", "ModTheSpire.jar"), ("1605833019", "BaseMod.jar")]:
        jar = workshop / item / name
        if not jar.is_file():
            jar = (game if item == "1605060445" else game / "mods") / name
        files.append(jar)
    for jar in files:
        if not jar.is_file():
            raise FileNotFoundError(jar)
    return os.pathsep.join(map(str, files))


def compile_to(dest, folder, cp):
    sources = [str(p) for p in (ROOT / folder).rglob("*.java")]
    subprocess.run(["javac", "-J-Dfile.encoding=UTF-8", "--release", "8", "-Xlint:-options",
                    "-encoding", "UTF-8", "-proc:none", "-classpath", cp, "-d", str(dest), *sources],
                   check=True)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser()
    parser.add_argument("--game", type=Path)
    parser.add_argument("--test", action="store_true")
    args = parser.parse_args()
    game = args.game.resolve() if args.game else steam_game()
    cp = classpath(game)
    if not (INDEX / "books.tsv").is_file():
        prepare()
    out = ROOT / "workshop/content/BetterVocab.jar"
    out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=ROOT / "build") as tmp:
        work = Path(tmp)
        compile_to(work / "classes", "src", cp)
        with zipfile.ZipFile(work / out.name, "w", zipfile.ZIP_DEFLATED) as jar:
            for folder in (work / "classes", ROOT / "resources", INDEX.parent):
                for f in sorted(folder.rglob("*")):
                    if f.is_file():
                        jar.write(f, f.relative_to(folder).as_posix())
        if args.test:
            test_cp = str(work / out.name) + os.pathsep + cp
            compile_to(work / "test", "test", test_cp)
            subprocess.run([str(game / "jre/bin/java.exe"), "-Dfile.encoding=UTF-8", "-ea",
                            "-cp", str(work / "test") + os.pathsep + test_cp, "bettervocab.StudyTest", tmp],
                           check=True)
        os.replace(work / out.name, out)
    print(f"{out} ({out.stat().st_size / 1048576:.1f} MiB)")


if __name__ == "__main__":
    main()
