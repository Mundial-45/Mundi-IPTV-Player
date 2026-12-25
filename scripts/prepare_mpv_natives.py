#!/usr/bin/env python3
"""Extract libmpv and drop duplicate libc++_shared.so plus optional x86 ABIs.

LibVLC already ships libc++_shared.so. Keeping both copies forces a pickFirst
rule that can defeat ABI excludes. Mundi keeps LibVLC's copy in the Full APK.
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
    for so in jni.rglob("libc++_shared.so"):
        so.unlink()
    leftover = list(jni.rglob("libc++_shared.so"))
    if leftover:
        raise SystemExit(f"libc++_shared.so still present: {leftover}")


if __name__ == "__main__":
    main()
