#!/usr/bin/env python3
"""material_check.py -- no source file uses a Material component (SPEC R03).

    python tools/material_check.py [repo]     # exit 1 on any finding, 2 when git lists no Kotlin file

Reads every Kotlin, Java, Gradle and version catalogue file git tracks or would add, in every module, for a Material
library by its package, its Maven group or Compose's Gradle shorthand. A component needs its package named, in an import
or in full, so none is used unseen. Android's own window theme (`Theme.Material`, in the themes files) is no component.
"""
import os
import re
import subprocess
import sys

KINDS = (".kt", ".kts", ".java", ".gradle", ".toml")
# androidx.compose.material, material3, material3.adaptive, material.icons; androidx.wear.compose.material;
# org.jetbrains.compose.material; compose.material3 and compose.materialIconsExtended in a Gradle file; and Google's
# com.google.android.material. And Glance's, for a home-screen widget: androidx.glance.material3, the glance-material3
# artifact, and androidx.glance.appwidget.components, whose buttons are styled as Material's.
MATERIAL = re.compile(
    r"\bcompose\s*\.\s*material|\bgoogle\s*\.\s*android\s*\.\s*material\b"
    r"|\bglance\s*\.\s*(?:material|appwidget\s*\.\s*components\b)|\bglance-material"
)


def main():
    repo = sys.argv[1] if len(sys.argv) > 1 else "."
    listed = ["git", "-C", repo, "ls-files", "-z", "--cached", "--others", "--exclude-standard"]
    out = subprocess.run(listed, check=True, capture_output=True).stdout
    files = sorted({p for p in out.decode("utf-8").split("\0") if p.endswith(KINDS) and os.path.isfile(os.path.join(repo, p))})
    if not any(p.endswith(".kt") for p in files):
        print("material_check: no Kotlin file found")
        return 2
    found = 0
    for path in files:
        with open(os.path.join(repo, path), encoding="utf-8") as f:
            for number, line in enumerate(f, 1):
                if MATERIAL.search(line):
                    found += 1
                    print(f"{path}:{number}: a Material component (R03): {line.strip()}")
    print(f"material_check: {len(files)} files, {found} findings")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
