"""Fit visible artwork to a 168 x 90 tile, preserving the original proportions."""
from PIL import Image, ImageChops, ImageStat, ImageOps, ImageDraw
import hashlib,io

def frame(image):
    alpha=image.getchannel("A")
    bounds=alpha.getbbox()
    if not bounds: raise ValueError("Empty artwork")
    mark=image.crop(bounds)
    w,h=mark.size
    # Estimate the exterior using the entire perimeter, not four pixels.
    edge=[mark.getpixel((x,y)) for x in range(w) for y in (0,h-1)]
    edge+=[mark.getpixel((x,y)) for y in range(h) for x in (0,w-1)]
    bg=tuple(sorted(c[i] for c in edge)[len(edge)//2] for i in range(3))
    def similar(c):
        return c[3]>=246 and max(abs(c[i]-bg[i]) for i in range(3))<=17
    if sum(map(similar,edge)) >= len(edge)*0.82:
        rgb=mark.convert("RGB")
        delta=ImageChops.difference(rgb,Image.new("RGB",mark.size,bg))
        r,g,b=delta.split()
        distance=ImageChops.lighter(r,ImageChops.lighter(g,b))
        mask=distance.point(lambda n:255 if n>22 else 0)
        box=ImageChops.multiply(mask,mark.getchannel("A")).getbbox()
        if box:
            x,y,X,Y=box
            crop=(max(x-1,0),max(y-1,0),min(w,X+1),min(h,Y+1))
            # Preserve enclosed whites, interior text and outlines.
            exterior=ImageOps.expand(distance.point(lambda n:0 if n<=17 else 255),border=1,fill=0)
            ImageDraw.floodfill(exterior,(0,0),128)
            outside=exterior.crop((1,1,w+1,h+1)).point(lambda n:0 if n==128 else 255)
            mark.putalpha(ImageChops.multiply(mark.getchannel("A"),outside))
            mark=mark.crop(crop)
    alpha=mark.getchannel("A")
    brightness=ImageStat.Stat(mark.convert("L"),alpha).mean[0]
    color=(233,237,243) if brightness<145 else (23,38,56)
    print("Fit",image.size,mark.size,"light" if brightness<145 else "dark")
    art=ImageOps.contain(mark,(160,82),Image.Resampling.LANCZOS)
    tile=Image.new("RGBA",(168,90))
    ImageDraw.Draw(tile).rounded_rectangle((0,0,167,89),radius=8,fill=color+(255,))
    tile.alpha_composite(art,((168-art.width)//2,(90-art.height)//2))
    return tile

def prepare(data):
    with Image.open(io.BytesIO(data)) as src:
        if src.width*src.height > 8000000 or src.format not in ("WEBP","JPEG","PNG") or getattr(src,"is_animated",False):
            raise ValueError("Invalid logo")
        image=src.convert("RGBA")
    tile=image if src.format=="WEBP" and image.size==(168,90) else frame(image)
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
            print("Source",name)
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
