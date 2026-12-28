"""Add classes.dex (stored uncompressed) to an APK produced by aapt2 link.

Usage: python tools/apkpack.py <base.apk> <classes.dex> <out.apk>
"""
import sys
import zipfile


def main():
    if len(sys.argv) != 4:
        print("usage: apkpack.py <base.apk> <classes.dex> <out.apk>")
        return 2
    base, dex, out = sys.argv[1:4]
    with zipfile.ZipFile(base) as zin, zipfile.ZipFile(out, "w") as zout:
        for info in zin.infolist():
            data = zin.read(info.filename)
            copy = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            copy.compress_type = info.compress_type
            copy.external_attr = info.external_attr
            zout.writestr(copy, data)
        with open(dex, "rb") as f:
            dex_bytes = f.read()
        entry = zipfile.ZipInfo("classes.dex", date_time=(2026, 1, 1, 0, 0, 0))
        entry.compress_type = zipfile.ZIP_STORED
        entry.external_attr = 0o644 << 16
        zout.writestr(entry, dex_bytes)
    print("packed %s + %s -> %s" % (base, dex, out))
    return 0


if __name__ == "__main__":
    sys.exit(main())
