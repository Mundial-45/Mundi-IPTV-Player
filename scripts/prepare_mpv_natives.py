#!/usr/bin/env python3
"""Extract libmpv natives, isolate libc++, and drop optional x86 ABIs.

libmpv 0.5.1 ships a newer libc++_shared.so (Clang 18/19). On armeabi-v7a,
libmpv.so needs std::__ndk1::to_chars, which LibVLC 3.6.5's older 32-bit
libc++_shared.so (Clang 9) does not export. Sharing one SONAME forced Full to
replace LibVLC's runtime and broke VLC with LinkageError.

libc++_shared.so and libmpv_shared.so are both 16 bytes, so SONAME and
DT_NEEDED strings can be rewritten in place. MPV then loads libmpv_shared.so
while LibVLC keeps its stock libc++_shared.so.
"""
from __future__ import annotations

import shutil
import sys
import zipfile
from pathlib import Path

OLD = b"libc++_shared.so"
NEW = b"libmpv_shared.so"


def isolate_libcxx(abi_dir: Path) -> None:
    if len(OLD) != len(NEW):
        raise SystemExit("MPV libc++ rename length mismatch")
    for so in sorted(abi_dir.glob("*.so")):
        data = so.read_bytes()
        if OLD in data:
            so.write_bytes(data.replace(OLD, NEW))
    src = abi_dir / OLD.decode()
    dest = abi_dir / NEW.decode()
    if src.exists():
        src.rename(dest)
    leftover = [p.name for p in abi_dir.glob("*.so") if OLD in p.read_bytes() or p.name == OLD.decode()]
    if leftover:
        raise SystemExit(f"{abi_dir.name} still references {OLD.decode()}: {leftover}")
    if not dest.is_file():
        raise SystemExit(f"{abi_dir.name} is missing {NEW.decode()}")
    if NEW not in dest.read_bytes():
        raise SystemExit(f"{dest} is missing SONAME {NEW.decode()}")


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
        isolate_libcxx(abi_dir)
        for name in ("libmpv.so", "libplayer.so", NEW.decode()):
            if not (abi_dir / name).is_file():
                missing.append(f"{abi}/{name}")
        needed = (abi_dir / "libmpv.so").read_bytes()
        if NEW not in needed:
            missing.append(f"{abi}/libmpv.so DT_NEEDED {NEW.decode()}")
        player = (abi_dir / "libplayer.so").read_bytes()
        if NEW not in player:
            missing.append(f"{abi}/libplayer.so DT_NEEDED {NEW.decode()}")
    if missing:
        raise SystemExit(f"libmpv AAR is missing natives: {missing}")


if __name__ == "__main__":
    main()
