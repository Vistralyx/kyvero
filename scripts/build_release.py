#!/usr/bin/env python3
"""Build locally, validate the mod files and build the exported Preset in isolation."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile


ROOT = Path(__file__).resolve().parents[1]
PRESET = ROOT / "preset-template"
VERSION = next(line.split("=", 1)[1] for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines()
               if line.startswith("kyvero_version="))
MATRIX = dict(
    line.split("=", 1)
    for line in (PRESET / "versions.properties").read_text(encoding="utf-8").splitlines()
    if line and not line.startswith("#")
)
TARGETS = tuple(key.removesuffix(".java") for key in MATRIX if key.endswith(".java"))
API_PACKAGE = "dev/kyvero/api/"
RELEASE = ROOT / "build" / "release" / VERSION
SDK = RELEASE / "sdk-maven"


def gradle(project, target, *tasks):
    wrapper = project / ("gradlew.bat" if os.name == "nt" else "gradlew")
    command = [str(wrapper.resolve())] if os.name == "nt" else ["sh", str(wrapper.resolve())]
    subprocess.run([*command, f"-Pminecraft={target}", "--console=plain", *tasks], cwd=project, check=True)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def inspect_mod(mod, target, mod_id):
    expected_java = MATRIX[f"{target}.java"]
    with zipfile.ZipFile(mod) as archive:
        metadata = json.loads(archive.read("fabric.mod.json"))
        depends = metadata["depends"]
        require(metadata["id"] == mod_id, f"{mod}: mod ID")
        require(metadata["version"] == VERSION, f"{mod}: mod version")
        require(metadata["environment"] == "client", f"{mod}: client environment")
        require(depends["minecraft"] == target, f"{mod}: exact Minecraft version")
        require(depends["java"] == f">={expected_java}", f"{mod}: Java metadata")
        require(depends["fabricloader"] == ">=" + MATRIX[f"{target}.loader"], f"{mod}: Fabric Loader")
        require(depends["fabric-api"] == ">=" + MATRIX[f"{target}.fabricApi"], f"{mod}: Fabric API")
        require(metadata["icon"] in archive.namelist(), f"{mod}: missing icon")
        source_resources = ROOT / "core/src/main/resources" if mod_id == "kyvero" else PRESET / "src/main/resources"
        require(archive.read(metadata["icon"]) == (source_resources / metadata["icon"]).read_bytes(),
                f"{mod}: packaged icon differs from the original")
        if mod_id == "kyvero":
            entrypoints = metadata["entrypoints"]["client"]
            for mixin in metadata["mixins"]:
                require(mixin in archive.namelist(), f"{mod}: mixin configuration {mixin}")
        else:
            require(depends["kyvero"] == f">={VERSION} <0.2.0", f"{mod}: KYVERO range")
            entrypoints = metadata["entrypoints"]["kyvero:module_provider"]
        require(len(entrypoints) == 1, f"{mod}: expected exactly one entrypoint")
        classes = inspect_classes(archive, int(expected_java) + 44, mod)
        require(entrypoints[0].replace(".", "/") + ".class" in classes, f"{mod}: entrypoint class missing")
        return classes


def inspect_classes(archive, major, path):
    files = archive.namelist()
    require(len(files) == len(set(files)), f"{path}: duplicate ZIP entries")
    classes = {name for name in files if name.endswith(".class")}
    require(classes, f"{path}: archive has no classes")
    for name in classes:
        magic, _, actual_major = struct.unpack(">IHH", archive.read(name)[:8])
        require(magic == 0xCAFEBABE and actual_major == major, f"{path}: class format of {name}")
    return classes


def sdk_files(target):
    suffix = f"{VERSION}-mc{target}"
    folder = SDK / "dev" / "kyvero" / "kyvero-api" / suffix
    stem = f"kyvero-api-{suffix}"
    return tuple(folder / (stem + ending) for ending in (".jar", ".pom", "-sources.jar"))


def inspect_sdk(target):
    binary, pom, sources = sdk_files(target)
    namespace = {"m": "http://maven.apache.org/POM/4.0.0"}
    project = ET.parse(pom).getroot()
    for tag, expected in {
        "groupId": "dev.kyvero",
        "artifactId": "kyvero-api",
        "version": f"{VERSION}-mc{target}",
    }.items():
        require(project.findtext(f"m:{tag}", namespaces=namespace) == expected, f"{pom}: {tag}")
    with zipfile.ZipFile(binary) as archive:
        classes = inspect_classes(archive, int(MATRIX[f"{target}.java"]) + 44, binary)
        require(all(name.startswith(API_PACKAGE) for name in classes), f"{binary}: implementation in SDK")
        require("fabric.mod.json" not in archive.namelist(), f"{binary}: SDK must have no mod metadata")
    with zipfile.ZipFile(sources) as archive:
        require(API_PACKAGE + "ModuleProvider.java" in archive.namelist(), f"{sources}: SDK sources")
    return classes


def create_zip(destination, files):
    with zipfile.ZipFile(destination, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path, name in sorted(files, key=lambda source: source[1]):
            entry = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            entry.create_system = 3
            mode = 0o755 if name.endswith("/gradlew") or name == "gradlew" else 0o644
            entry.external_attr = (0o100000 | mode) << 16
            archive.writestr(entry, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)


def below(root, allowed):
    for path in root.rglob("*"):
        if path.is_file() and allowed(path.relative_to(root)):
            yield path, path.relative_to(root).as_posix()


def template_file(relative):
    return relative.parts[0] in {"gradle", "src"} or len(relative.parts) == 1 and relative.name in {
        "AGENTS.md", "CLAUDE.md", "LICENSE", "README.md", "README.de.md", "build.gradle",
        "gradle.properties", "gradlew", "gradlew.bat", "settings.gradle", "target-settings.gradle",
        "versions.properties", ".gitignore",
    }


def package_template(targets):
    sdk_archive = RELEASE / f"kyvero-sdk-{VERSION}.zip"
    include = {path for target in targets for path in sdk_files(target)}
    sdk_assets = [(path, path.relative_to(SDK).as_posix()) for path in include]
    sdk_assets += [(ROOT / "docs" / "sdk.md", "README.md"), (ROOT / "LICENSE", "LICENSE")]
    create_zip(sdk_archive, sdk_assets)
    template = RELEASE / f"kyvero-preset-template-{VERSION}.zip"
    sources = list(below(PRESET, template_file))
    if not (PRESET / "LICENSE").is_file():
        sources.append((ROOT / "LICENSE", "LICENSE"))
    create_zip(template, sources + [
        (path, f"sdk-maven/{path.relative_to(SDK).as_posix()}") for path in sorted(include)
    ])
    return template


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--target", choices=TARGETS, action="append", help="Build and validate a subset for CI.")
    parser.add_argument("--scratch", type=Path, help="Parent for the fresh, separately unpacked template.")
    parser.add_argument("--offline", action="store_true", help="Use an already populated Gradle dependency cache.")
    args = parser.parse_args()
    targets = args.target or TARGETS
    if args.scratch is not None:
        args.scratch.mkdir(parents=True, exist_ok=True)
    RELEASE.mkdir(parents=True, exist_ok=True)
    mods = RELEASE / "mods"
    mods.mkdir(exist_ok=True)
    options = ["--offline"] if args.offline else []
    for target in targets:
        gradle(ROOT, target, "build", "publish", f"-PkyveroSdkOutput={SDK}", *options)
        filename = f"kyvero-core-{VERSION}-mc{target}.jar"
        shutil.copy2(ROOT / "build" / "libs" / filename, mods / filename)
        classes = inspect_mod(mods / filename, target, "kyvero")
        sdk_classes = inspect_sdk(target)
        require({name for name in classes if name.startswith(API_PACKAGE)} == sdk_classes,
                f"{filename}: SDK must correspond to the API provided by Core")

    template = package_template(targets)
    with tempfile.TemporaryDirectory(prefix="kyvero-preset-verify-", dir=args.scratch) as fresh:
        project = Path(fresh)
        with zipfile.ZipFile(template) as archive:
            archive.extractall(fresh)
        if os.name != "nt":
            (project / "gradlew").chmod(0o755)
        for target in targets:
            gradle(project, target, "build", *options)
            filename = f"kyvero-preset-{VERSION}-mc{target}.jar"
            shutil.copy2(project / "build" / "libs" / filename, mods / filename)
            classes = inspect_mod(mods / filename, target, "kyvero_preset")
            require(not any(name.startswith(API_PACKAGE) for name in classes), f"{filename}: embedded SDK")

    files = [mods / f"kyvero-{mod}-{VERSION}-mc{target}.jar" for target in targets for mod in ("core", "preset")]
    files.extend([template, RELEASE / f"kyvero-sdk-{VERSION}.zip"])
    hashes = [f"{sha256(path)}  {path.relative_to(RELEASE).as_posix()}" for path in sorted(files)]
    (RELEASE / "SHA256SUMS.txt").write_text("\n".join(hashes) + "\n", encoding="utf-8")
    print(f"Verified the local builds and standalone template for {', '.join(targets)} in {RELEASE}")


if __name__ == "__main__":
    main()
