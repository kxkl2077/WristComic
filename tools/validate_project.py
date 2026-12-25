"""Static sanity checks for the WristComic project.

This is not a Kotlin compiler. It catches the mistakes that are cheap to catch
without an Android SDK: broken XML, missing resources, package/path mismatches,
unbalanced brackets, and missing demo assets.
"""
from __future__ import annotations

import re
import sys
import zipfile
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app" / "src" / "main"
RES = APP / "res"
errors: list[str] = []
warnings: list[str] = []


def fail(message: str) -> None:
    errors.append(message)


def warn(message: str) -> None:
    warnings.append(message)


def check_xml() -> None:
    for path in list(RES.rglob("*.xml")) + [APP / "AndroidManifest.xml"]:
        try:
            ElementTree.parse(path)
        except Exception as exc:  # noqa: BLE001
            fail(f"XML parse failed: {path.relative_to(ROOT)}: {exc}")


def resource_names() -> set[tuple[str, str]]:
    names: set[tuple[str, str]] = set()
    for path in RES.rglob("*"):
        if not path.is_file():
            continue
        folder = path.parent.name
        kind = folder.split("-", 1)[0]
        if kind == "values" and path.suffix == ".xml":
            try:
                root = ElementTree.parse(path).getroot()
            except Exception:  # noqa: BLE001 - reported by check_xml
                continue
            for child in root:
                name = child.attrib.get("name")
                if name:
                    tag = "string" if child.tag == "string" else child.tag
                    names.add((tag, name))
            continue
        names.add((kind, path.stem))
    return names


def check_manifest_resources() -> None:
    manifest = (APP / "AndroidManifest.xml").read_text(encoding="utf-8")
    available = resource_names()
    refs = set(re.findall(r"@(mipmap|drawable|color|string|style)/([A-Za-z0-9_.]+)", manifest))

    for kind, name in sorted(refs):
        if (kind, name) not in available:
            fail(f"Manifest references missing @{kind}/{name}")

    for path in RES.rglob("*.xml"):
        text = path.read_text(encoding="utf-8")
        for kind, name in re.findall(r"@(color|drawable|string|style|mipmap)/([A-Za-z0-9_.]+)", text):
            if (kind, name) not in available and kind not in {"style"}:
                fail(f"{path.relative_to(ROOT)} references missing @{kind}/{name}")


def check_kotlin() -> None:
    for path in sorted((APP / "java").rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        expected = ".".join(path.relative_to(APP / "java").parts[:-1])
        match = re.search(r"^package\s+([\w.]+)\s*$", text, re.MULTILINE)
        if not match:
            fail(f"Missing package declaration: {path.relative_to(ROOT)}")
        elif match.group(1) != expected:
            fail(
                f"Package mismatch: {path.relative_to(ROOT)} declares "
                f"{match.group(1)}, expected {expected}"
            )
        if "TODO" in text or "FIXME" in text:
            warn(f"Placeholder marker in {path.relative_to(ROOT)}")

        stripped = strip_kotlin(text)
        pairs = {"{": "}", "(": ")", "[": "]"}
        stack: list[tuple[str, int]] = []
        for index, char in enumerate(stripped):
            if char in pairs:
                stack.append((char, index))
            elif char in pairs.values():
                if not stack or pairs[stack[-1][0]] != char:
                    fail(f"Unbalanced '{char}' in {path.relative_to(ROOT)} at offset {index}")
                    break
                stack.pop()
        if stack:
            char, index = stack[-1]
            fail(f"Unclosed '{char}' in {path.relative_to(ROOT)} at offset {index}")


def strip_kotlin(text: str) -> str:
    """Remove comments and string literals so bracket checks are meaningful."""
    result: list[str] = []
    i = 0
    length = len(text)
    while i < length:
        if text.startswith('"""', i):
            end = text.find('"""', i + 3)
            i = length if end == -1 else end + 3
            result.append(" ")
            continue
        char = text[i]
        if char == '"':
            i += 1
            while i < length:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == '"':
                    i += 1
                    break
                i += 1
            result.append(" ")
            continue
        if char == "'":
            i += 1
            while i < length:
                if text[i] == "\\":
                    i += 2
                    continue
                if text[i] == "'":
                    i += 1
                    break
                i += 1
            result.append(" ")
            continue
        if text.startswith("//", i):
            end = text.find("\n", i)
            i = length if end == -1 else end
            continue
        if text.startswith("/*", i):
            end = text.find("*/", i + 2)
            i = length if end == -1 else end + 2
            continue
        result.append(char)
        i += 1
    return "".join(result)


def check_assets_and_archives() -> None:
    demo = APP / "assets" / "demo"
    pages = sorted(list(demo.glob("*.jpg")) + list(demo.glob("*.png"))) if demo.exists() else []
    if len(pages) != 7:
        fail(f"Expected 7 demo pages, found {len(pages)} in {demo.relative_to(ROOT)}")
    try:
        from PIL import Image
    except ImportError:
        warn("Pillow is not installed; skipped demo image dimension check")
        Image = None

    if Image is not None:
        for page in pages:
            try:
                with Image.open(page) as image:
                    if image.size != (900, 1350):
                        fail(f"{page.name} is {image.size}, expected (900, 1350)")
            except Exception as exc:  # noqa: BLE001
                fail(f"Cannot inspect {page.name}: {exc}")

    sample = ROOT / "samples" / "极其猫与大肥鱼.cbz"
    if not sample.exists():
        fail("Missing samples/极其猫与大肥鱼.cbz")
    else:
        try:
            with zipfile.ZipFile(sample) as archive:
                images = [
                    name
                    for name in archive.namelist()
                    if name.lower().endswith((".png", ".jpg", ".jpeg", ".webp"))
                ]
                if len(images) != 7:
                    fail(f"Sample CBZ contains {len(images)} images, expected 7")
        except Exception as exc:  # noqa: BLE001
            fail(f"Sample CBZ is not a readable zip: {exc}")

    jar = ROOT / "gradle" / "wrapper" / "gradle-wrapper.jar"
    if not jar.exists():
        fail("Missing gradle/wrapper/gradle-wrapper.jar")
    else:
        try:
            with zipfile.ZipFile(jar) as archive:
                if "org/gradle/wrapper/GradleWrapperMain.class" not in archive.namelist():
                    fail("Gradle wrapper jar is missing GradleWrapperMain.class")
        except Exception as exc:  # noqa: BLE001
            fail(f"Gradle wrapper jar is invalid: {exc}")


def check_gradle() -> None:
    for name in ("settings.gradle.kts", "build.gradle.kts", "app/build.gradle.kts"):
        if not (ROOT / name).exists():
            fail(f"Missing {name}")

    app_gradle = (ROOT / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    for needle in (
        'namespace = "com.wristcomic"',
        'applicationId = "com.wristcomic"',
        "compileSdk = 34",
        "minSdk = 30",
        'id("org.jetbrains.kotlin.plugin.compose")',
        'top.yukonga.miuix.kmp:miuix:',
    ):
        if needle not in app_gradle:
            fail(f"app/build.gradle.kts is missing: {needle}")


def main() -> int:
    check_xml()
    check_manifest_resources()
    check_kotlin()
    check_assets_and_archives()
    check_gradle()

    for message in warnings:
        print(f"WARN  {message}")
    for message in errors:
        print(f"ERROR {message}")

    if errors:
        print(f"\n{len(errors)} error(s)")
        return 1
    print(f"\nOK: static checks passed ({len(warnings)} warning(s))")
    return 0


if __name__ == "__main__":
    sys.exit(main())