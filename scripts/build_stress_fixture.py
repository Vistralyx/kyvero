"""Build the opt-in stress fixture against one of the exported SDKs."""
import argparse
import json
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZIP_DEFLATED, ZipFile

from build_release import MATRIX, ROOT, SDK, TARGETS, VERSION

JAVA = {target: int(MATRIX[f"{target}.java"]) for target in TARGETS}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", choices=JAVA, required=True)
    parser.add_argument("--sdk-maven", type=Path, default=SDK)
    options = parser.parse_args()
    version = options.target
    coordinate = f"{VERSION}-mc{version}"
    api = options.sdk_maven / "dev" / "kyvero" / "kyvero-api" / coordinate / f"kyvero-api-{coordinate}.jar"
    if not api.is_file():
        parser.error(f"Build or extract the SDK repository first: {api}")
    metadata = {
        "schemaVersion": 1,
        "id": "kyvero_stress",
        "name": "KYVERO Development Fixture",
        "version": VERSION,
        "environment": "client",
        "entrypoints": {"kyvero:module_provider": ["dev.kyvero.fixture.StressProvider"]},
        "depends": {"kyvero": VERSION, "minecraft": version, "java": f">={JAVA[version]}"},
        "license": "MIT",
    }
    source = ROOT / "core/src/test/fixture/dev/kyvero/fixture/StressProvider.java"
    output = ROOT / "build" / "fixtures" / f"kyvero-stress-{coordinate}.jar"
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="kyvero-stress-") as directory:
        subprocess.run(["javac", "--release", str(JAVA[version]), "-encoding", "UTF-8",
                        "-cp", str(api.resolve()), "-d", directory, str(source)], check=True)
        classes = Path(directory)
        with ZipFile(output, "w", ZIP_DEFLATED) as jar:
            for file in sorted(classes.rglob("*.class")):
                jar.write(file, file.relative_to(classes).as_posix())
            jar.writestr("fabric.mod.json", json.dumps(metadata, ensure_ascii=False))
            jar.write(ROOT / "LICENSE", "LICENSE_KYVERO")
    print(output)


if __name__ == "__main__":
    main()
