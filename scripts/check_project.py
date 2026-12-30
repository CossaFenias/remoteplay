"""Read project metadata and design evidence without invoking a build tool."""

import hashlib
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.parse import unquote, urlsplit

import android_tokens
import windows_tokens

try:
    import tomllib
except ModuleNotFoundError:  # Python 3.10 with an existing TOML reader
    import tomli as tomllib

ROOT = Path(__file__).resolve().parents[1]
ANDROID = ROOT / "apps/android"
DESIGN = ROOT / "docs/design"


def read(path):
    return path.read_text(encoding="utf-8-sig")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check_rust():
    workspace = tomllib.loads(read(ROOT / "Cargo.toml"))["workspace"]
    version = workspace["package"]["version"]
    toolchain = tomllib.loads(read(ROOT / "rust-toolchain.toml"))["toolchain"]
    require(re.fullmatch(r"\d+\.\d+\.\d+", toolchain["channel"]), "Pin stable Rust")
    require(workspace["package"]["publish"] is False, "Private packages only")
    lock = tomllib.loads(read(ROOT / "Cargo.lock"))["package"]
    for member in workspace["members"]:
        package = tomllib.loads(read(ROOT / member / "Cargo.toml"))["package"]
        require(package["version"]["workspace"], f"{member}: inherit version")
        require(any(p["name"] == package["name"] and p["version"] == version
                    for p in lock), f"{member}: stale Cargo.lock")
    print(f"Rust {toolchain['channel']}, workspace {version}")
    return version


def check_android(version):
    catalog = tomllib.loads(read(ANDROID / "gradle/libs.versions.toml"))
    for pin in catalog["versions"].values():
        require(re.fullmatch(r"\d+\.\d+\.\d+", pin), f"Unpinned plugin: {pin}")
    dist = dict(line.split("=", 1) for line in read(ANDROID / "gradle-version.env").splitlines())
    require(re.fullmatch(r"\d+\.\d+(\.\d+)?", dist["GRADLE_VERSION"]), "Gradle version")
    require(re.fullmatch("[a-f0-9]{64}", dist["GRADLE_SHA256"]), "Gradle checksum")
    app = ANDROID / "app"
    build = read(app / "build.gradle.kts")
    for value in ('versionName = "' + version + '"', "minSdk = 21", "LockMode.STRICT"):
        require(value in build, f"Missing Android setting: {value}")
    kotlin = catalog["versions"]["kotlin"]
    lock = read(app / "gradle.lockfile")
    require(f"org.jetbrains.kotlin:kotlin-stdlib:{kotlin}=" in lock, "Stale Kotlin lock")
    compose = catalog["versions"]["compose"]
    require(f"androidx.compose.runtime:runtime-android:{compose}=" in lock, "Stale Compose lock")
    require('include("armeabi-v7a", "arm64-v8a")' in build and
            "isUniversalApk = false" in build, "Keep two separate ARM APKs")
    require('applicationId = "com.cossa.remoteplay"' in build, "Unexpected application ID")
    for path in (app / "src/main").rglob("*.xml"):
        ET.parse(path)
    print(f"Android API 21, Compose {compose}, Kotlin {kotlin}, Gradle {dist['GRADLE_VERSION']}")


def check_docs():
    docs = list(ROOT.glob("*.md")) + list((ROOT / "docs").rglob("*.md"))
    for doc in docs:
        for href in re.findall(r"\]\(([^)\s]+)\)", read(doc)):
            link = urlsplit(href)
            if not link.scheme and link.path:
                target = (doc.parent / unquote(link.path)).resolve()
                require(target.is_relative_to(ROOT) and target.is_file(), f"{doc}: {href}")
    json.loads(read(DESIGN / "tokens.json"))
    frames = json.loads(read(DESIGN / "manifest.json"))
    # A single node can have multiple device variants.
    require(len({frame["file"] for frame in frames}) == len(frames) == 46, "Frame count")
    for frame in frames:
        data = (DESIGN / frame["file"]).read_bytes()
        require(len(data) == frame["bytes"] and
                hashlib.sha256(data).hexdigest() == frame["sha256"].lower(), frame["file"])
    print(f"{len(docs)} Markdown files, {len(frames)} reference checksums")


def check_visual_inputs():
    require(read(android_tokens.TARGET) == android_tokens.generate(), "Regenerate Android tokens")
    require(read(windows_tokens.TARGET) == windows_tokens.generate(), "Regenerate Slint tokens")
    geometry = json.loads(read(DESIGN / "tokens.json"))["geometry"]
    frames = list((DESIGN / "references/windows").glob("*.jpg"))
    require(len(frames) == 17, "Windows reference count")
    for reference in frames:
        require(reference.stem in geometry, f"Missing anchors: {reference.name}")
        for x, y, w, h in geometry[reference.stem].values():
            require(0 <= x < x + w <= 360 and 0 <= y < y + h <= 520, reference.name)
    for folder, width, height in (("android", 840, 400), ("tablet", 1000, 560)):
        for reference in (DESIGN / "references" / folder).glob("*.jpg"):
            require(geometry.get(reference.stem), f"Missing anchors: {reference.name}")
            for x, y, w, h in geometry[reference.stem].values():
                require(0 <= x < x + w <= width and 0 <= y < y + h <= height, reference.name)
    for resource in (ANDROID / "app/src/demo").rglob("*.xml"):
        ET.parse(resource)
    for svg in (ROOT / "assets/icons").glob("*.svg"):
        ET.parse(svg)


def check_format():
    for folder in ("apps", "crates", "scripts", ".github/workflows"):
        for path in (ROOT / folder).rglob("*"):
            if path.suffix in {".rs", ".kt", ".kts", ".py", ".rb", ".yml", ".toml", ".slint"}:
                source = read(path)
                require(source.endswith("\n"), f"{path}: missing final newline")
                require(not re.search(r"[ \t]+$|^\t", source, re.M), f"{path}: whitespace")


if __name__ == "__main__":
    check_android(check_rust())
    check_docs()
    check_visual_inputs()
    check_format()
