#!/usr/bin/env python3
"""apktool 'b' drops / moves META-INF/xposed/* etc.; copy them back into the rebuilt APK.

Usage: python3 add_meta.py <apktool-original-dir> <rebuilt.apk>
  <apktool-original-dir> is the 'original' subdir produced by apktool d (it holds META-INF/...).
"""
import os
import sys
import zipfile

FILES = [
    "META-INF/xposed/java_init.list",
    "META-INF/xposed/module.prop",
    "META-INF/xposed/scope.list",
    "META-INF/version-control-info.textproto",
    "META-INF/com/android/build/gradle/app-metadata.properties",
]


def main():
    if len(sys.argv) != 3:
        print(__doc__)
        return 1
    src, apk = sys.argv[1], sys.argv[2]
    z = zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED)
    for a in FILES:
        p = os.path.join(src, a)
        if os.path.exists(p):
            z.write(p, a)
            print("added", a)
        else:
            print("missing", p)
    z.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
