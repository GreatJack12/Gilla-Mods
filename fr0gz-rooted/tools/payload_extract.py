"""Copies assets/payload.dat out of the original Zako Launcher APK."""
import os
import shutil
import sys
import zipfile

src, dst = sys.argv[1], sys.argv[2]
os.makedirs(os.path.dirname(dst), exist_ok=True)
with zipfile.ZipFile(src) as z:
    info = z.getinfo("assets/payload.dat")
    with z.open(info) as zin, open(dst, "wb") as out:
        shutil.copyfileobj(zin, out, 1024 * 1024)
print("payload.dat extracted:", os.path.getsize(dst), "bytes")
