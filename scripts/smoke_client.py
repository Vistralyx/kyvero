#!/usr/bin/env python3
"""Use the published Fabric profile and untouched vanilla client in an isolated Windows game directory."""

import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import urllib.request
import zipfile


ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build" / "smoke-client"
GRADLE = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
LOOM = GRADLE / "caches" / "fabric-loom"
LAUNCHER = Path(os.environ["APPDATA"]) / ".minecraft"
MATRIX = dict(line.split("=", 1) for line in
              (ROOT / "preset-template" / "versions.properties").read_text().splitlines() if line)
TARGETS = tuple(key.split(".loader")[0] for key in MATRIX if key.endswith(".loader"))


def fetch(url):
    with urllib.request.urlopen(url, timeout=60) as response:
        return response.read()


def digest(path, sha1):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha1").hexdigest() == sha1


def cache_file(destination, url, sha1=None):
    if not destination.is_file() or sha1 and not digest(destination, sha1):
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(fetch(url))
        if sha1 and not digest(destination, sha1):
            raise ValueError(f"Hash mismatch for {destination.name}")
    return destination


def matches(rule):
    system = rule.get("os", {})
    return (
        system.get("name", "windows") == "windows"
        and system.get("arch", "x86_64") in ("x86_64", "amd64")
        and not system.get("version")
        and not any(rule.get("features", {}).values())
    )


def allowed(library):
    rules = library.get("rules")
    if not rules:
        return True
    result = False
    for rule in rules:
        if matches(rule):
            result = rule["action"] == "allow"
    return result


def maven_path(name):
    group, artifact, version, *classifier = name.split(":")
    file = "-".join((artifact, version, *classifier)) + ".jar"
    return "/".join((group.replace(".", "/"), artifact, version, file))


def library_file(item):
    if "downloads" in item:
        artifact = item["downloads"]["artifact"]
        path, url, sha1 = artifact["path"], artifact["url"], artifact["sha1"]
    else:
        path = maven_path(item["name"])
        url, sha1 = item["url"] + path, item.get("sha1")
    installed = LAUNCHER / "libraries" / path
    if installed.is_file() and (not sha1 or digest(installed, sha1)):
        return installed
    group, artifact_id, version, *_ = item["name"].split(":")
    gradle_cache = GRADLE / "caches" / "modules-2" / "files-2.1" / group / artifact_id / version
    for candidate in gradle_cache.glob(f"*/{Path(path).name}"):
        if not sha1 or digest(candidate, sha1):
            return candidate
    return cache_file(WORK / "libraries" / path, url, sha1)


def prepare_assets(minecraft, index):
    for folder, identifier in ((LOOM / "assets", f"{minecraft}-{index['id']}"), (LAUNCHER / "assets", index["id"])):
        if (folder / "indexes" / f"{identifier}.json").is_file():
            return folder, identifier
    folder = WORK / "assets" / minecraft
    identifier = index["id"]
    index_file = cache_file(folder / "indexes" / f"{identifier}.json", index["url"], index["sha1"])

    def object_file(digest_name):
        relative = Path("objects") / digest_name[:2] / digest_name
        preferred = folder / relative
        if preferred.is_file():
            return
        for existing in (LOOM / "assets" / relative, LAUNCHER / "assets" / relative):
            if existing.is_file():
                preferred.parent.mkdir(parents=True, exist_ok=True)
                try:
                    os.link(existing, preferred)
                except OSError:
                    shutil.copy2(existing, preferred)
                return
        cache_file(preferred, f"https://resources.download.minecraft.net/{digest_name[:2]}/{digest_name}", digest_name)

    data = json.loads(index_file.read_bytes())
    with ThreadPoolExecutor(max_workers=12) as executor:
        tuple(executor.map(object_file, {file["hash"] for file in data["objects"].values()}))
    return folder, identifier


def java_arg(value):
    return '"' + str(value).replace("\\", "\\\\").replace('"', '\\"') + '"'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=TARGETS)
    parser.add_argument("scenario", help="Unique game directory name for this test.")
    parser.add_argument("--mod", type=Path, action="append", default=[])
    parser.add_argument("--with-api", action="store_true")
    parser.add_argument("--width", type=int, default=1280)
    parser.add_argument("--height", type=int, default=720)
    parser.add_argument("--java", type=Path, help="Path to java.exe for this game target.")
    parser.add_argument("--graphics", choices=("opengl", "vulkan"), help="Set the preferred backend on 26.2 or 26.3.")
    parser.add_argument("--prepare-only", action="store_true")
    parser.add_argument("--wait", action="store_true")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-z0-9][a-z0-9-]*", args.scenario):
        parser.error("Use a lowercase scenario name with letters, digits or hyphens.")
    mc = args.target
    if args.graphics and mc not in ("26.2", "26.3"):
        parser.error("--graphics requires 26.2 or 26.3.")
    loader = MATRIX[f"{mc}.loader"]
    details_path = LOOM / mc / "mojang_minecraft_info.json"
    if details_path.is_file():
        details = json.loads(details_path.read_bytes())
    else:
        manifest = json.loads(fetch("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        version = next(item for item in manifest["versions"] if item["id"] == mc)
        details_path = cache_file(WORK / "clients" / f"{mc}.json", version["url"], version["sha1"])
        details = json.loads(details_path.read_bytes())
    profile = json.loads(fetch(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{loader}/profile/json"))
    vanilla = details["downloads"]["client"]
    client = LOOM / mc / "minecraft-client.jar"
    if not client.is_file() or not digest(client, vanilla["sha1"]):
        client = cache_file(WORK / "clients" / f"{mc}.jar", vanilla["url"], vanilla["sha1"])
    vanilla_libraries = [
        item for item in details["libraries"] if allowed(item) and item.get("downloads", {}).get("artifact")
    ]
    fabric_names = {item["name"].rsplit(":", 1)[0] for item in profile["libraries"]}
    selected = profile["libraries"] + [
        item for item in vanilla_libraries if item["name"].rsplit(":", 1)[0] not in fabric_names
    ]
    with ThreadPoolExecutor(max_workers=12) as executor:
        libraries = list(executor.map(library_file, selected))
    assets, index = prepare_assets(mc, details["assetIndex"])
    game = WORK / f"{mc}-{args.scenario}"
    game.mkdir(parents=True, exist_ok=True)
    if args.graphics:
        options = game / "options.txt"
        lines = options.read_text(encoding="utf-8").splitlines() if options.is_file() else []
        if not any(line.startswith("version:") for line in lines):
            with zipfile.ZipFile(client) as vanilla_jar:
                data_version = json.loads(vanilla_jar.read("version.json"))["world_version"]
            lines.insert(0, f"version:{data_version}")
        lines = [line for line in lines if not line.startswith("preferredGraphicsBackend:")]
        lines.append("preferredGraphicsBackend:" + json.dumps(args.graphics))
        options.write_text("\n".join(lines) + "\n", encoding="utf-8")
    mods = game / "mods"
    mods.mkdir(exist_ok=True)
    selected_mods = list(args.mod)
    if args.with_api:
        api = MATRIX[f"{mc}.fabricApi"]
        filename = f"fabric-api-{api}.jar"
        selected_mods.append(cache_file(WORK / "fabric-api" / filename,
                             f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/{filename}"))
    for jar in selected_mods:
        shutil.copy2(jar, mods / jar.name)
    args_file = game / "launch.args"
    java = args.java
    if java is None and "JAVA_HOME" in os.environ:
        java = Path(os.environ["JAVA_HOME"]) / "bin" / "java.exe"
    if java is None and shutil.which("java"):
        java = Path(shutil.which("java"))
    if java is None or not java.is_file():
        parser.error("Provide a valid Java executable via --java, JAVA_HOME or PATH.")
    cmd = [
        "-Xmx2G", "--enable-native-access=ALL-UNNAMED", "-Dfabric.development=false",
        "-cp", os.pathsep.join(str(path) for path in [*libraries, client]), profile["mainClass"],
        "--version", profile["id"], "--gameDir", str(game), "--assetsDir", str(assets),
        "--assetIndex", index, "--username", "KYVERO_Test", "--accessToken", "0",
        "--uuid", "00a103cd-6fa3-4412-8a09-e36f50f33417",
        "--versionType", "release", "--width", str(args.width), "--height", str(args.height),
    ]
    args_file.write_text("\n".join(java_arg(value) for value in cmd) + "\n", encoding="utf-8")
    print(game, flush=True)
    if args.prepare_only:
        return
    with (game / "launcher.log").open("w", encoding="utf-8") as log:
        process = subprocess.Popen([str(java.resolve()), "@" + str(args_file)], cwd=game,
                                   stdout=log, stderr=subprocess.STDOUT)
        print(f"Minecraft PID {process.pid}", flush=True)
        if args.wait:
            raise SystemExit(process.wait())


if __name__ == "__main__":
    main()
