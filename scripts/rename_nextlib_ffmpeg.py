#!/usr/bin/env python3
"""Rename NextLib FFmpeg .so files so they can coexist with libmpv.

NextLib 0.8.4 ships FFmpeg 6.0 as libavcodec.so / libavutil.so / libswresample.so /
libswscale.so. libmpv 1.0.0 ships FFmpeg n8.1 under the same names. Android loads
one copy of each SONAME, so the two engines cannot share those filenames.

The replacement names keep the original byte length so ELF SONAME and NEEDED
strings can be rewritten in place. NextLib's Java loader only calls
System.loadLibrary("media3ext"); the FFmpeg libraries are pulled in as DT_NEEDED
entries of libmedia3ext.so.
"""
from __future__ import annotations

import shutil
import sys
import zipfile
from pathlib import Path

RENAMES = {
    b"libavcodec.so": b"libnxcodec.so",
    b"libavutil.so": b"libnlutil.so",
    b"libswresample.so": b"libnlresample.so",
    b"libswscale.so": b"libnxscale.so",
}


def rewrite(data: bytes) -> bytes:
    out = data
    for old, new in RENAMES.items():
        if len(old) != len(new):
            raise SystemExit(f"rename length mismatch: {old!r} -> {new!r}")
        out = out.replace(old, new)
    return out


def extract_aar(aar: Path, dest: Path) -> None:
    if dest.exists():
        shutil.rmtree(dest)
    dest.mkdir(parents=True)
    with zipfile.ZipFile(aar) as zf:
        zf.extractall(dest)


def rename_jni(jni: Path) -> None:
    if not jni.is_dir():
        raise SystemExit(f"missing jni folder: {jni}")
    for abi_dir in sorted(p for p in jni.iterdir() if p.is_dir()):
        for so in sorted(abi_dir.glob("*.so")):
            so.write_bytes(rewrite(so.read_bytes()))
        for old, new in RENAMES.items():
            src = abi_dir / old.decode()
            if src.exists():
                src.rename(abi_dir / new.decode())


def main() -> None:
    if len(sys.argv) not in (3, 4):
        raise SystemExit("usage: rename_nextlib_ffmpeg.py <nextlib.aar> <outdir> [drop-x86=0|1]")
    aar = Path(sys.argv[1])
    out = Path(sys.argv[2])
    extract_aar(aar, out)
    classes = out / "classes.jar"
    if not classes.is_file():
        raise SystemExit("NextLib AAR is missing classes.jar")
    rename_jni(out / "jni")
    if len(sys.argv) == 4 and sys.argv[3] == "1":
        for abi in ("x86", "x86_64"):
            shutil.rmtree(out / "jni" / abi, ignore_errors=True)
    leftover = [p.name for p in (out / "jni").rglob("libav*.so")]
    leftover += [p.name for p in (out / "jni").rglob("libsw*.so")]
    if leftover:
        raise SystemExit(f"NextLib FFmpeg libraries were not renamed: {leftover}")


if __name__ == "__main__":
    main()
