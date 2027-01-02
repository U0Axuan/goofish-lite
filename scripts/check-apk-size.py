"""Measure signed APKs directly, including alignment and signing overhead."""
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED


def measure(path):
    with ZipFile(path) as apk:
        files = [f for f in apk.infolist() if f.filename.endswith(".dex")]
        if not files:
            raise ValueError("missing DEX")
        size = path.stat().st_size
        print(f"APK_BYTES={size} DEX_PACKED={sum(f.compress_size for f in files)} "
              f"DEX_RAW={sum(f.file_size for f in files)} FILE={path.name}")
        return size


def verify(old, new):
    before, after = measure(old), measure(new)
    print(f"APK_SAVED_BYTES={before-after} REDUCTION={1-after/before:.2%}")
    if after >= 20 * 1024 * 1024:
        raise ValueError("Release exceeds the 20 MiB download target")
    with ZipFile(new) as apk:
        dex = [f for f in apk.infolist() if f.filename.endswith(".dex")]
        if any(f.compress_type != ZIP_DEFLATED for f in dex):
            raise ValueError("Expected compressed DEX")
        worker = b"Lio/github/u0axuan/goofishlite/data/WatchWorker;"
        if not any(worker in apk.read(f) for f in dex):
            raise ValueError("Scheduled alerts worker name was not retained")
        for asset in ("LICENSE", "THIRD_PARTY_NOTICES.md", "Apache-2.0.txt"):
            if apk.read("assets/" + asset) != (Path("app/src/main/assets") / asset).read_bytes():
                raise ValueError("Packaged asset mismatch: " + asset)


if __name__ == "__main__":
    verify(Path(sys.argv[1]), Path(sys.argv[2]))
