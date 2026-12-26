#!/usr/bin/env python3
"""Extract LibVLC and drop its libc++_shared.so plus optional x86 ABIs.

The Full APK keeps MPV's newer libc++_shared.so so both libvlc/libvlcjni and
libmpv/libplayer resolve their C++ symbols from one runtime.
"""
from __future__ import annotations

import shutil
import sys
import zipfile
from pathlib import Path


def main() -> None:
    if len(sys.argv) not in (3, 4):
        raise SystemExit("usage: prepare_vlc_natives.py <libvlc.aar> <outdir> [drop-x86=0|1]")
    aar = Path(sys.argv[1])
    out = Path(sys.argv[2])
    drop_x86 = len(sys.argv) == 4 and sys.argv[3] == "1"
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    with zipfile.ZipFile(aar) as zf:
        zf.extractall(out)
    if not (out / "classes.jar").is_file():
        raise SystemExit("LibVLC AAR is missing classes.jar")
    jni = out / "jni"
    if drop_x86:
        for abi in ("x86", "x86_64"):
            shutil.rmtree(jni / abi, ignore_errors=True)
    for so in jni.rglob("libc++_shared.so"):
        so.unlink()
    leftover = list(jni.rglob("libc++_shared.so"))
    if leftover:
        raise SystemExit(f"LibVLC libc++_shared.so still present: {leftover}")
    missing = []
    for abi in ("armeabi-v7a", "arm64-v8a"):
        abi_dir = jni / abi
        if not abi_dir.is_dir():
            continue
        for name in ("libvlc.so", "libvlcjni.so"):
            if not (abi_dir / name).is_file():
                missing.append(f"{abi}/{name}")
    if missing:
        raise SystemExit(f"LibVLC AAR is missing natives: {missing}")


if __name__ == "__main__":
    main()
