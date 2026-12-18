#!/usr/bin/env python3
"""Apply the smali patches in ../patches to an apktool-decompiled Opusetta v2.3.4 tree.

Usage: python3 apply_patches.py <apktool-out-dir>
"""
import os
import subprocess
import sys

here = os.path.dirname(os.path.abspath(__file__))
pdir = os.path.join(here, "..", "patches")


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        return 1
    apkt = os.path.abspath(sys.argv[1])
    for name in sorted(os.listdir(pdir)):
        if not name.endswith(".patch"):
            continue
        path = os.path.join(pdir, name)
        r = subprocess.run(["patch", "-p1", "--no-backup-if-mismatch", "-i", path], cwd=apkt)
        print(name, "->", "ok" if r.returncode == 0 else "FAILED", r.returncode)
        if r.returncode != 0:
            return r.returncode
    return 0


if __name__ == "__main__":
    sys.exit(main())
