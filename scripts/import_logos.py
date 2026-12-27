"""Import an approved collection, preserving already framed WebP bytes."""
import hashlib
import io
import re
import sys
import zipfile
from pathlib import Path
from PIL import Image, ImageOps, ImageStat

def prepare(data):
    with Image.open(io.BytesIO(data)) as src:
        if src.width*src.height > 8000000 or src.format != "WEBP" or src.is_animated:
            raise ValueError("Invalid logo")
        image=src.convert("RGBA")
    box=image.getchannel("A").getbbox()
    if not box:
        raise ValueError("Blank logo")
    if image.size!=(168,90):
        mark=ImageOps.contain(image.crop(box),(160,82),Image.Resampling.LANCZOS)
        dark=ImageStat.Stat(mark.convert("L"),mark.getchannel("A")).mean[0]<145
        image=Image.new("RGBA",(168,90),"#e9edf3" if dark else "#172638")
        image.alpha_composite(mark,((168-mark.width)//2,(90-mark.height)//2))
        buf=io.BytesIO()
        image.save(buf,"WEBP",lossless=True,exact=True)
        data=buf.getvalue()
    return hashlib.sha256(image.tobytes()).hexdigest()[:24]+".webp",data

def main(archive):
    names={}
    images={}
    with zipfile.ZipFile(archive) as z:
        if sum(f.file_size for f in z.infolist())>64000000:
            raise ValueError("Oversized collection")
        for entry in z.infolist():
            name=Path(entry.filename).name.lower()
            if entry.is_dir() or not name.endswith(".webp"):continue
            if not re.fullmatch(r"[\w\u064b-\u065f+.-]+-(?:es|sp|fr|ma|ar)\.webp",name):
                raise ValueError(name)
            key,data=prepare(z.read(entry))
            if names.setdefault(name,key)!=key:raise ValueError(name)
            images.setdefault(key,data)
    if len(names)<700:raise ValueError("Expected the complete collection")
    # Verified incorrect source labels in the supplied archive.
    for bad,good in [("mecca","makkah-tv"),("al-nas","islam-al-nas-tv")]:
        names[bad+"-ar.webp"]=names[good+"-ar.webp"]
    # The supplied Al Majd Quran badge actually says Al Masriya.
    names.pop("al-majd-quran-ar.webp",None)
    folder=Path("Logos/168")
    folder.mkdir(parents=True,exist_ok=True)
    for key in set(names.values()):
        (folder/key).write_bytes(images[key])
    Path("Logos/names.tsv").write_text("".join(f"{n}\t{names[n]}\n" for n in sorted(names)),encoding="utf-8")
    print(len(names),"names",len(set(names.values())),"unique files")

if __name__=="__main__":main(sys.argv[1])
