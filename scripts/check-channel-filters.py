"""Run after :app:compileDebugKotlin. Requires JDK 17, Python 3 and the Gradle wrapper cache."""
import os
import sqlite3
import subprocess
import tempfile
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
gradle = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle"))
stdlib = next((gradle / "wrapper/dists").glob("gradle-8.9-bin/*/gradle-8.9/lib/kotlin-stdlib-1.9.23.jar"))
classes = root / "app/build/tmp/kotlin-classes/debug"
with tempfile.TemporaryDirectory() as tmp:
    entry = Path(tmp) / "FilterSql.java"
    entry.write_text("""class FilterSql {
 public static void main(String[] args) {
  System.out.print(com.mundi.iptvplayer.ChannelFiltersKt.channelFilters(true,true,true,100L,true));
 }
}""")
    filters = subprocess.check_output(["java", "-cp", os.pathsep.join(map(str, (classes, stdlib))), str(entry)], text=True)

source = (root / "app/src/main/java/Library.kt").read_text(encoding="utf-8")
statements = re.findall(r'execSQL\("([^"]+)"\)', source)
db = sqlite3.connect(":memory:")
for sql in statements:
    if sql.startswith(("CREATE TABLE media", "CREATE TABLE guide", "CREATE INDEX programs",
                       "ALTER TABLE media ADD COLUMN logo", "ALTER TABLE media ADD COLUMN guideLogo",
                       "ALTER TABLE media ADD COLUMN plays")):
        db.execute(sql)
db.execute("CREATE TABLE locks(kind TEXT,value TEXT,PRIMARY KEY(kind,value))")
db.executemany("INSERT INTO media(src,title,genre,epg,movie,token,fav,plays) VALUES(1,?,'TV','demo',0,?,1,8)",
               ((f"News {i} {q}", f"{i}{q}") for i in range(5000) for q in ["SD", "HD"]))
db.execute(next(x for x in statements if x.startswith("CREATE INDEX IF NOT EXISTS quality")))
assert db.execute("SELECT COUNT(*),sum(fav),sum(plays) FROM media").fetchone() == (10000, 10000, 80000)
query = "SELECT COUNT(*) FROM media m WHERE m.hidden=0 " + filters
assert db.execute(query).fetchone() == (5000,)
assert db.execute(query + " AND m.title LIKE '% SD'").fetchone() == (0,)
db.execute("INSERT INTO locks VALUES('item','42HD')")
assert db.execute(query + " AND m.title='News 42 SD'").fetchone() == (1,)
for title in ["TV +1", "TV +2H", "TV (+1)", "TV +1 HD", "TV UTC+1", "TV GMT-5", "Event 1"]:
    db.execute("INSERT INTO media(src,title,genre,movie) VALUES(1,?,'TV',0)", (title,))
    assert db.execute(query + " AND m.title=?", (title,)).fetchone() == (0,), title
db.close()
print("SQLite filter checks passed")
