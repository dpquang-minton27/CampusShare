#!/usr/bin/env python3
"""Static preflight for CampusShare Firebase APK testing (no Firebase access)."""
import argparse
import json
from pathlib import Path
import sys

EXPECTED_PACKAGE = "com.example.baocaocuoiky"


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--project", type=Path, default=Path("."))
    args = p.parse_args()
    root = args.project.resolve()
    errors, warnings, checks = [], [], []

    def require(relative):
        path = root / relative
        if path.is_file():
            checks.append("OK   " + relative)
            return path
        errors.append("MISSING " + relative)
        return None

    jpath = require("app/google-services.json")
    if jpath:
        try:
            cfg = json.loads(jpath.read_text(encoding="utf-8"))
            names = {c.get("client_info", {}).get("android_client_info", {}).get("package_name")
                     for c in cfg.get("client", [])}
            if EXPECTED_PACKAGE not in names:
                errors.append("Firebase Android package mismatch: expected " + EXPECTED_PACKAGE)
            project_id = cfg.get("project_info", {}).get("project_id")
            if not project_id:
                errors.append("google-services.json missing project_info.project_id")
            else:
                checks.append("Firebase project configured: " + str(project_id))
        except (ValueError, OSError) as e:
            errors.append("Invalid google-services.json: " + str(e))

    for relative in [
        "settings.gradle.kts", "gradlew.bat", "app/build.gradle.kts",
        "app/src/main/AndroidManifest.xml", "firebase.json",
        "docs/firebase/firestore.rules", "docs/firebase/storage.rules",
        "docs/firebase/firestore.indexes.json",
        "rules-tests/rules.test.cjs", "rules-tests/firebase-regression.test.cjs",
        "app/src/main/java/com/example/baocaocuoiky/data/remote/FirestoreAdminService.kt",
    ]:
        require(relative)

    gradle = root / "app/build.gradle.kts"
    if gradle.is_file():
        code = gradle.read_text(encoding="utf-8")
        if "CAMPUSSHARE_BACKEND" not in code:
            errors.append("Gradle patch missing CAMPUSSHARE_BACKEND")
        if "buildConfig = true" not in code:
            errors.append("Gradle patch missing buildConfig = true")

    manifest = root / "app/src/main/AndroidManifest.xml"
    if manifest.is_file():
        if 'android:allowBackup="false"' not in manifest.read_text(encoding="utf-8"):
            warnings.append("Application backup is not explicitly disabled")

    rules = root / "docs/firebase/firestore.rules"
    if rules.is_file():
        r = rules.read_text(encoding="utf-8")
        if "function admin()" not in r or "getAfter(" not in r:
            warnings.append("Firestore rules differ from the expected baseline")

    warnings += [
        "This check CANNOT verify that cloud Security Rules are deployed.",
        "Check Firebase Auth UID against Firestore users/{uid}; legacy u1/u2/admin1 may not match.",
        "Run Firestore Emulator tests BEFORE production rule deployment.",
        "Use a separate Firebase test project; never overwrite existing documents blindly.",
    ]
    print("\n".join(checks))
    for msg in warnings:
        print("WARN", msg)
    for msg in errors:
        print("FAIL", msg)
    print(f"RESULT: {len(errors)} errors / {len(warnings)} cautions")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
