"""Validate and bundle the current collection. No network or Pillow needed at build time."""
from pathlib import Path
import re, shutil

root=Path(__file__).resolve().parents[1]
src=root/"Logos"
out=root/"app/build/generated/spainLogos"
if out.exists(): shutil.rmtree(out)
out.mkdir(parents=True)
keys=set()
for line in (src/"names.tsv").read_text(encoding="utf-8").splitlines():
    name,key=line.split("\t")
    if not re.fullmatch("[a-f0-9]{24}[.]webp",key):raise ValueError(key)
    keys.add(key)
assert keys=={p.name for p in (src/"168").iterdir()}
shutil.copyfile(src/"names.tsv",out/"names.tsv")
shutil.copytree(src/"168",out/"168")
