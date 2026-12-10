"""Build the separate in-game verification fixture against the final Core JAR."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZIP_DEFLATED, ZipFile

from build_release import RELEASE, ROOT, VERSION

CACHE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches" / "modules-2" / "files-2.1"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--core", type=Path, default=RELEASE / "mods" / f"kyvero-core-{VERSION}-mc1.21.11.jar")
    parser.add_argument("--loader", type=Path, help="Local Fabric Loader 0.18.6 JAR, if outside the Gradle cache")
    args = parser.parse_args()
    loader = args.loader or next(
        (CACHE / "net.fabricmc/fabric-loader/0.18.6").glob("*/fabric-loader-0.18.6.jar"), None
    )
    if loader is None or not loader.is_file() or not args.core.is_file():
        parser.error("Build or provide KYVERO Core for 1.21.11 and Fabric Loader 0.18.6.")
    source = ROOT / "development" / "ClientSmoke.java"
    output = ROOT / "build" / "fixtures" / "kyvero-runtime-smoke.jar"
    output.parent.mkdir(parents=True, exist_ok=True)
    metadata = {
        "schemaVersion": 1,
        "id": "kyvero_runtime_smoke",
        "name": "KYVERO Runtime Verification Fixture",
        "version": VERSION,
        "environment": "client",
        "entrypoints": {"client": ["dev.kyvero.smoke.ClientSmoke"]},
        "depends": {"kyvero": VERSION},
        "license": "MIT",
    }
    with tempfile.TemporaryDirectory(prefix="kyvero-runtime-") as directory:
        classpath = os.pathsep.join(str(item.resolve()) for item in (args.core, loader))
        subprocess.run(["javac", "--release", "21", "-encoding", "UTF-8", "-cp", classpath,
                        "-d", directory, str(source)], check=True)
        classes = Path(directory)
        with ZipFile(output, "w", ZIP_DEFLATED) as jar:
            for file in sorted(classes.rglob("*.class")):
                jar.write(file, file.relative_to(classes).as_posix())
            jar.writestr("fabric.mod.json", json.dumps(metadata))
            jar.write(ROOT / "LICENSE", "LICENSE_KYVERO")
    print(output)


if __name__ == "__main__":
    main()
