#!/usr/bin/env python3
"""Extract libmpv natives and drop optional x86 ABIs.

libmpv 0.5.1 ships a newer libc++_shared.so (Clang 18/19). On armeabi-v7a,
libmpv.so needs std::__ndk1::to_chars, which LibVLC 3.6.5's older 32-bit
libc++_shared.so (Clang 9) does not export. Mundi therefore keeps MPV's
backward-compatible libc++_shared.so and drops LibVLC's copy.
"""
from __future__ import annotations

import shutil
import sys
import zipfile
from pathlib import Path


def main() -> None:
    if len(sys.argv) not in (3, 4):
        raise SystemExit("usage: prepare_mpv_natives.py <libmpv.aar> <outdir> [drop-x86=0|1]")
    aar = Path(sys.argv[1])
    out = Path(sys.argv[2])
    drop_x86 = len(sys.argv) == 4 and sys.argv[3] == "1"
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    with zipfile.ZipFile(aar) as zf:
        zf.extractall(out)
    if not (out / "classes.jar").is_file():
        raise SystemExit("libmpv AAR is missing classes.jar")
    jni = out / "jni"
    if drop_x86:
        for abi in ("x86", "x86_64"):
            shutil.rmtree(jni / abi, ignore_errors=True)
    missing = []
    for abi in ("armeabi-v7a", "arm64-v8a"):
        abi_dir = jni / abi
        if not abi_dir.is_dir():
            continue
        for name in ("libmpv.so", "libplayer.so", "libc++_shared.so"):
            if not (abi_dir / name).is_file():
                missing.append(f"{abi}/{name}")
    if missing:
        raise SystemExit(f"libmpv AAR is missing natives: {missing}")


if __name__ == "__main__":
    main()
