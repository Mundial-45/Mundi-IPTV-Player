"""Fit visible artwork to a 168 x 90 tile, preserving the original proportions."""
from PIL import Image, ImageChops, ImageStat, ImageOps, ImageDraw
import hashlib,io

def frame(image):
    alpha=image.getchannel("A")
    bounds=alpha.getbbox()
    if not bounds: raise ValueError("Empty artwork")
    mark=image.crop(bounds)
    w,h=mark.size
    # Only ignore flat exterior padding when all four edge samples agree.
    samples=[mark.getpixel(p) for p in [(w//2,0),(w//2,h-1),(0,h//2),(w-1,h//2)]]
    if min(c[3] for c in samples)>=245 and all(max(abs(a-b) for a,b in zip(samples[0],s))<=5 for s in samples):
        bg=samples[0][:3]
        delta=ImageChops.difference(mark.convert("RGB"),Image.new("RGB",mark.size,bg))
        r,g,b=delta.split()
        mask=ImageChops.lighter(r,ImageChops.lighter(g,b)).point(lambda n:255 if n>10 else 0)
        box=ImageChops.multiply(mask,mark.getchannel("A")).getbbox()
        if box:
            x,y,X,Y=box
            crop=(max(x-2,0),max(y-2,0),min(w,X+2),min(h,Y+2))
            if crop[2]-crop[0]<w*0.90 and crop[3]-crop[1]<h*0.90:
                mark=mark.crop(crop)
            elif image.size==(168,90) and bounds==(0,0,168,90):
                return image
        color=bg
    else:
        brightness=ImageStat.Stat(mark.convert("L"),mark.getchannel("A")).mean[0]
        color=(233,237,243) if brightness<145 else (23,38,56)
    art=ImageOps.contain(mark,(160,82),Image.Resampling.LANCZOS)
    tile=Image.new("RGBA",(168,90))
    ImageDraw.Draw(tile).rounded_rectangle((0,0,167,89),radius=8,fill=color+(255,))
    tile.alpha_composite(art,((168-art.width)//2,(90-art.height)//2))
    return tile

def prepare(data):
    with Image.open(io.BytesIO(data)) as src:
        if src.width*src.height > 8000000 or src.format not in ("WEBP","JPEG","PNG") or src.is_animated:
            raise ValueError("Invalid logo")
        image=src.convert("RGBA")
    tile=frame(image)
    if tile is not image or src.format!="WEBP":
        buf=io.BytesIO()
        tile.save(buf,"WEBP",lossless=True,exact=True)
        data=buf.getvalue()
    return hashlib.sha256(tile.tobytes()).hexdigest()[:24]+".webp",data

import sys,zipfile,re
from pathlib import Path
def main(archive):
    folder=Path("Logos/168")
    index=Path("Logos/names.tsv")
    names=dict(line.split("\t") for line in index.read_text().splitlines())
    with zipfile.ZipFile(archive) as z:
        assert sum(e.file_size for e in z.infolist())<64000000
        seen={}
        for entry in z.infolist():
            name=Path(entry.filename).name.lower()
            if entry.is_dir() or not name.endswith((".webp",".jpg",".png",".jpeg")):continue
            name=Path(name).stem+".webp"
            if not re.fullmatch(r"[\w\u064b-\u065f+.-]+-(?:es|sp|fr|ma|ar)\.webp",name):raise ValueError(name)
            key,data=prepare(z.read(entry))
            assert seen.setdefault(name,key)==key
            names[name]=key
            (folder/key).write_bytes(data)
    assert seen
    keys=set(names.values())
    for path in folder.glob("*.webp"):
        if path.name not in keys:path.unlink()
    assert keys=={p.name for p in folder.iterdir()}
    index.write_text("".join(f"{n}\t{names[n]}\n" for n in sorted(names)),encoding="utf-8")
    print("Imported",len(seen),"total",len(names),"images",len(keys))
if __name__=="__main__":main(sys.argv[1])
