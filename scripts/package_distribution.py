"""Assemble binary and source downloads from a verified build/release directory."""
import argparse
from pathlib import Path
import shutil

from build_release import RELEASE, ROOT, TARGETS, VERSION, below, create_zip, sha256

EXCLUDE = {".git", ".gradle", ".idea", ".vscode", "__pycache__", "build", "run", "out"}
PREFIX = f"kyvero-{VERSION}"
MOD_ICON = ROOT / "core/src/main/resources/assets/kyvero/mod-icon.png"


def files_under(directory, prefix=""):
    return [(path, prefix + name) for path, name in below(
        directory, lambda name: not set(name.parts).intersection(EXCLUDE)
    )]


def package(output):
    output.mkdir(parents=True, exist_ok=True)
    mods = [
        f"kyvero-{kind}-{VERSION}-mc{target}.jar"
        for target in TARGETS for kind in ("core", "preset")
    ]
    downloads = [RELEASE / "mods" / name for name in mods]
    downloads += [RELEASE / f"kyvero-{kind}-{VERSION}.zip" for kind in ("preset-template", "sdk")]
    missing = [path for path in downloads if not path.is_file()]
    if missing:
        raise FileNotFoundError("Verified release input is missing: " + ", ".join(str(path) for path in missing))
    included = [Path(shutil.copyfile(path, output / path.name)) for path in downloads]

    for kind, members in (
        ("source", files_under(ROOT, "kyvero/")),
        ("branding", files_under(ROOT / "branding") + [(ROOT / "LICENSE", "LICENSE"), (MOD_ICON, "kyvero-mod-icon.png")]),
        ("addon-skill", files_under(ROOT / "skills") + [(ROOT / "LICENSE", "LICENSE")]),
        ("release-texts", files_under(ROOT / "release")),
    ):
        destination = output / f"kyvero-{kind}-{VERSION}.zip"
        create_zip(destination, members)
        included.append(destination)

    report = output / f"{PREFIX}-build-test.md"
    shutil.copyfile(ROOT / "docs" / "build-test.md", report)
    included.append(report)
    preview = output / "kyvero-menu-empty.png"
    shutil.copyfile(ROOT / "branding" / "gallery" / "menu-empty.png", preview)
    included.append(preview)
    hud_preview = output / "kyvero-hud-editor.png"
    shutil.copyfile(ROOT / "branding" / "gallery" / "hud-editor.png", hud_preview)
    included.append(hud_preview)
    icon = output / "kyvero-mod-icon.png"
    shutil.copyfile(MOD_ICON, icon)
    included.append(icon)
    bundle = output / f"{PREFIX}-release.zip"
    checksum_file = output / "SHA256SUMS.txt"
    write_sums(checksum_file, included)
    create_zip(bundle, [(path, path.name) for path in [*included, checksum_file]])
    write_sums(checksum_file, [*included, bundle])


def write_sums(destination, included):
    lines = (f"{sha256(path)}  {path.name}" for path in sorted(included))
    destination.write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    package(parser.parse_args().out)
