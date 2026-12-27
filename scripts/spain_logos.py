"""Generate a local lookup table. Never include third-party URLs in the APK."""
import json
from pathlib import Path

root = Path(__file__).resolve().parents[1]
folder = root / "Logos/España"
paths = {p.name for p in folder.glob("*.webp")}
rows = []
for item in json.loads((folder / "index.json").read_text(encoding="utf-8")):
    name = item.get("logo")
    if name and name in paths:
        rows.append((name, item.get("id") or "", item.get("name") or ""))
listed = {row[0] for row in rows}
rows.extend((name, "", "") for name in sorted(paths - listed))
output = root / "app/build/generated/spainLogos/spain.tsv"
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text("".join("\t".join(row) + "\n" for row in rows), encoding="utf-8")

artwork = []
for line in (root / "Logos/artwork.tsv").read_text(encoding="utf-8").splitlines():
    path, source, aliases = line.split("\t")
    if not (root / "Logos" / path).is_file() or ".." in path or path.startswith("/"):
        raise ValueError(path)
    artwork.append(f"{path}\t{aliases}\n")
output.with_name("artwork.tsv").write_text("".join(artwork), encoding="utf-8")

# These two transparent marks need a light surface on dark themes.
for name in ("IberaliaCaza.webp", "IberaliaPesca.webp"):
    output.with_name(name).write_bytes((root / "Logos/TV" / name).read_bytes())
