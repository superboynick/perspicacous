"""Run python integrity.py from anywhere. Add a Windows app folder to check its game JARs."""
from pathlib import Path
import hashlib
import sys
from zipfile import ZipFile

HERE = Path(__file__).resolve().parent


def check(root, manifest):
    root = root.resolve()
    seen = set()
    for line in manifest.read_text(encoding="utf-8-sig").splitlines():
        digest, relative = line.split("  ", 1)
        target = (root / relative).resolve()
        if root not in target.parents or target in seen or len(digest) != 64:
            raise ValueError(f"Unexpected manifest row: {relative}")
        if hashlib.sha256(target.read_bytes()).hexdigest() != digest.lower():
            raise ValueError(f"Checksum differs: {relative}")
        seen.add(target)
    if not seen:
        raise ValueError(f"Empty manifest: {manifest.name}")
    print(f"{len(seen)} files match {manifest.name}")


def check_tapes(app):
    manifest = HERE / "Versus/Clocks/Expected/inputs.sha256"
    names = set()
    with ZipFile(app / "cutline-1.0.0.jar") as solo, ZipFile(app / "versus-1.0.0.jar") as dual:
        for row in manifest.read_text(encoding="utf-8-sig").splitlines():
            digest, name = row.split("  ", 1)
            archive = dual if name.startswith("versus/") else solo
            if hashlib.sha256(archive.read(name)).hexdigest() != digest.lower():
                raise ValueError(f"Recording differs: {name}")
            names.add(name)
    if len(names) != 89:
        raise ValueError("Unexpected number of unique recordings")
    print("89 embedded recordings match the reference inputs")


if __name__ == "__main__":
    check(HERE, HERE / "SHA256SUMS.txt")
    if len(sys.argv) > 1:
        game = Path(sys.argv[1])
        if (game / "app").is_dir():
            game = game / "app"
        check(game, HERE / "Game.sha256")
        check_tapes(game)
