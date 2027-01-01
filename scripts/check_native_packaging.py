#!/usr/bin/env python3
"""Verify DT_NEEDED closure and C++ symbol resolution for Full and Lite natives."""
from __future__ import annotations

import hashlib
import subprocess
import sys
import zipfile
from pathlib import Path

SYSTEM = {
    "libc.so",
    "libm.so",
    "libdl.so",
    "liblog.so",
    "libandroid.so",
    "libz.so",
    "libEGL.so",
    "libGLESv2.so",
    "libOpenSLES.so",
    "libmediandk.so",
    "libjnigraphics.so",
    "libOpenMAXAL.so",
    "libaaudio.so",
    "libvulkan.so",
    "libstdc++.so",
}
ABIS = ("armeabi-v7a", "arm64-v8a")
CXX_IGNORE = {"__cxa_atexit", "__cxa_finalize", "__cxa_thread_atexit_impl"}
STOCK_VLC_CXX = {
    "armeabi-v7a": "092a44574c247982e265743acb1227e11a2f079a765814fef1b627dbfb2b79d5",
    "arm64-v8a": "ab4e6c71b96b851de45a8a9bd86369e7dbc2130a44b3b4520564be94847910f2",
}
STOCK_LIBVLC = {
    "armeabi-v7a": "39f4ebcb03e87292afe707499df12b75f5ba456d2bf088ee9dad2fbed2889066",
    "arm64-v8a": "dc1c1ab8c6a4d9a742cb68c75b6aeebbca3d81286114d13f53e451324f26f211",
}
IKEV2_PLUGIN_SYMBOLS = (
    "android_log_plugin_create",
    "socket_default_plugin_create",
    "openssl_plugin_create",
    "nonce_plugin_create",
    "pkcs1_plugin_create",
    "pem_plugin_create",
    "x509_plugin_create",
    "xcbc_plugin_create",
    "kdf_plugin_create",
    "revocation_plugin_create",
    "eap_identity_plugin_create",
    "eap_mschapv2_plugin_create",
    "eap_md5_plugin_create",
    "eap_gtc_plugin_create",
    "eap_tls_plugin_create",
)
IKEV2_LIBS = (
    "libstrongswan.so",
    "libcharon.so",
    "libipsec.so",
    "libandroidbridge.so",
)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    digest.update(path.read_bytes())
    return digest.hexdigest()


def run(cmd: list[str]) -> str:
    return subprocess.check_output(cmd, text=True, stderr=subprocess.STDOUT)


def needed(path: Path) -> list[str]:
    names = []
    for line in run(["readelf", "-d", str(path)]).splitlines():
        if "(NEEDED)" in line:
            names.append(line.split("[", 1)[1].rstrip("]"))
    return names


def dynsyms(path: Path, defined: bool) -> set[str]:
    flag = "--defined-only" if defined else "--undefined-only"
    names = set()
    for line in run(["nm", "-D", flag, str(path)]).splitlines():
        parts = line.split()
        if not parts:
            continue
        names.add(parts[-1].split("@", 1)[0])
    names.discard("U")
    return names


def cxx_undef(path: Path) -> set[str]:
    return {
        name
        for name in dynsyms(path, False)
        if (name.startswith("_Z") or name.startswith("__cxa") or "ndk1" in name)
        and name not in CXX_IGNORE
    }


def extract_apk(apk: Path, dest: Path) -> Path:
    if dest.exists():
        import shutil

        shutil.rmtree(dest)
    dest.mkdir(parents=True)
    with zipfile.ZipFile(apk) as zf:
        for info in zf.infolist():
            if info.filename.startswith("lib/") and info.filename.endswith(".so"):
                zf.extract(info, dest)
    return dest / "lib"


def check_tree(libroot: Path, edition: str) -> list[str]:
    errors = []
    for abi in ABIS:
        abi_dir = libroot / abi
        if not abi_dir.is_dir():
            errors.append(f"{edition} {abi}: missing ABI folder")
            continue
        present = {p.name for p in abi_dir.glob("*.so")}
        defined = {}
        for so in abi_dir.glob("*.so"):
            defined[so.name] = dynsyms(so, True)
        union = set().union(*defined.values()) if defined else set()
        for so in sorted(abi_dir.glob("*.so")):
            for dep in needed(so):
                if dep not in present and dep not in SYSTEM:
                    errors.append(f"{edition} {abi}/{so.name}: missing DT_NEEDED {dep}")
            for sym in sorted(cxx_undef(so)):
                if sym not in union:
                    errors.append(f"{edition} {abi}/{so.name}: unresolved C++ symbol {sym}")
        if edition == "full":
            for req in (
                "libvlc.so",
                "libvlcjni.so",
                "libc++_shared.so",
                "libmpv.so",
                "libplayer.so",
                "libmpv_shared.so",
                "libmedia3ext.so",
                "libnxcodec.so",
                "libstrongswan.so",
                "libcharon.so",
                "libipsec.so",
                "libandroidbridge.so",
            ):
                if req not in present:
                    errors.append(f"{edition} {abi}: missing {req}")
            if "libc++_shared.so" in present and sha256(abi_dir / "libc++_shared.so") != STOCK_VLC_CXX[abi]:
                errors.append(f"{edition} {abi}/libc++_shared.so: is not the stock LibVLC 3.6.5 runtime")
            if "libvlc.so" in present and sha256(abi_dir / "libvlc.so") != STOCK_LIBVLC[abi]:
                errors.append(f"{edition} {abi}/libvlc.so: is not the stock LibVLC 3.6.5 binary")
            if "libc++_shared.so" in present and "libvlc.so" in present:
                vlc_need = needed(abi_dir / "libvlc.so")
                if "libc++_shared.so" not in vlc_need:
                    errors.append(f"{edition} {abi}/libvlc.so: expected DT_NEEDED libc++_shared.so")
                if "libmpv_shared.so" in vlc_need:
                    errors.append(f"{edition} {abi}/libvlc.so: must not need libmpv_shared.so")
                vlc_exports = defined["libc++_shared.so"]
                missing = sorted(sym for sym in cxx_undef(abi_dir / "libvlc.so") if sym not in vlc_exports)
                if missing:
                    errors.append(f"{edition} {abi}/libvlc.so: C++ symbols missing from libc++_shared.so: {missing[:8]}")
            if "libmpv.so" in present:
                mpv_need = needed(abi_dir / "libmpv.so")
                if "libmpv_shared.so" not in mpv_need:
                    errors.append(f"{edition} {abi}/libmpv.so: expected DT_NEEDED libmpv_shared.so")
                if "libc++_shared.so" in mpv_need:
                    errors.append(f"{edition} {abi}/libmpv.so: must not need libc++_shared.so")
                mpv_exports = defined.get("libmpv_shared.so", set())
                missing = sorted(sym for sym in cxx_undef(abi_dir / "libmpv.so") if sym not in mpv_exports)
                if missing:
                    errors.append(f"{edition} {abi}/libmpv.so: C++ symbols missing from libmpv_shared.so: {missing[:8]}")
            if "libplayer.so" in present:
                player_need = needed(abi_dir / "libplayer.so")
                if "libc++_shared.so" in player_need:
                    errors.append(f"{edition} {abi}/libplayer.so: must not need libc++_shared.so")
            for ffmpeg in (
                "libavcodec.so",
                "libavformat.so",
                "libavutil.so",
                "libavfilter.so",
                "libavdevice.so",
                "libswresample.so",
                "libswscale.so",
                "libpostproc.so",
            ):
                if ffmpeg in present and b"libc++_shared.so" in (abi_dir / ffmpeg).read_bytes():
                    errors.append(f"{edition} {abi}/{ffmpeg}: still references libc++_shared.so")
        ikev2_defined = set()
        for lib in IKEV2_LIBS:
            path = abi_dir / lib
            if path.is_file():
                ikev2_defined |= defined.get(lib, dynsyms(path, True))
                needed_libs = needed(path)
                for dep in needed_libs:
                    if dep not in present and dep not in SYSTEM:
                        errors.append(f"{edition} {abi}/{lib}: missing DT_NEEDED {dep}")
                    if dep not in SYSTEM and dep not in IKEV2_LIBS and dep not in present:
                        errors.append(f"{edition} {abi}/{lib}: unexpected DT_NEEDED {dep}")
                if "libc++_shared.so" in needed_libs:
                    errors.append(f"{edition} {abi}/{lib}: must not need libc++_shared.so")
        missing_plugins = [sym for sym in IKEV2_PLUGIN_SYMBOLS if sym not in ikev2_defined]
        if missing_plugins:
            errors.append(f"{edition} {abi}: strongSwan plugin symbols missing: {missing_plugins}")
        if edition == "lite":
            banned = [
                name
                for name in present
                if name.startswith("libvlc")
                or name in {"libc++_shared.so", "libmpv.so", "libplayer.so", "libmpv_shared.so", "libavcodec.so"}
            ]
            if banned:
                errors.append(f"{edition} {abi}: unexpected natives {banned}")
            for req in ("libmedia3ext.so", "libnxcodec.so", "libnlutil.so", "libnlresample.so", "libnxscale.so", "libstrongswan.so", "libcharon.so", "libipsec.so", "libandroidbridge.so"):
                if req not in present:
                    errors.append(f"{edition} {abi}: missing {req}")
            media = abi_dir / "libmedia3ext.so"
            if media.is_file():
                for dep in needed(media):
                    if dep.startswith("libav") or dep.startswith("libsw"):
                        errors.append(f"{edition} {abi}/libmedia3ext.so: un-renamed DT_NEEDED {dep}")
    return errors


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("usage: check_native_packaging.py <full.apk|libdir> [lite.apk|libdir]")
    errors = []
    work = Path("/tmp/mundi-native-check")
    for index, arg in enumerate(sys.argv[1:], start=1):
        path = Path(arg)
        edition = "full" if index == 1 else "lite"
        if path.suffix == ".apk":
            libroot = extract_apk(path, work / edition)
        else:
            libroot = path
        errors.extend(check_tree(libroot, edition))
    if errors:
        print("\n".join(errors))
        raise SystemExit(1)
    print("native packaging ok")


if __name__ == "__main__":
    main()
