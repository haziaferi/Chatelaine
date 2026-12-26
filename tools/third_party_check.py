#!/usr/bin/env python3
"""third_party_check.py -- the list of code taken from elsewhere, held against the files in the repo (SPEC R23).

    python tools/third_party_check.py [repo]     # exit 1 on any finding, 2 when the list names no file

Checks that every file THIRD_PARTY.md lists is tracked by git, so a moved or renamed file keeps its row. A path ending
in /* must hold at least one tracked file. It cannot know that an unlisted file was taken from elsewhere.
"""
import os
import re
import subprocess
import sys

ROW = re.compile(r"^\| `([^`]+)` \|", re.M)


def main():
    repo = sys.argv[1] if len(sys.argv) > 1 else "."
    with open(os.path.join(repo, "THIRD_PARTY.md"), encoding="utf-8") as f:
        listed = ROW.findall(f.read())
    if not listed:
        print("third_party_check: THIRD_PARTY.md lists no file")
        return 2
    out = subprocess.run(["git", "-C", repo, "ls-files", "-z"], check=True, capture_output=True).stdout
    tracked = set(out.decode("utf-8").split("\0"))
    missing = [p for p in listed
               if not (any(t.startswith(p[:-1]) for t in tracked) if p.endswith("/*") else p in tracked)]
    for p in missing:
        print(f"THIRD_PARTY.md lists a file that is not in the repo: {p}")
    print(f"third_party_check: {len(listed)} listed, {len(missing)} missing")
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
