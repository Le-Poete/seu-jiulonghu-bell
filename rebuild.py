from pathlib import Path as P
import gzip
import tempfile,subprocess,zipfile,sys,os,io,hashlib,re,json
from team_update import MAIN_JAR,read_pack,rewrite
base=P(__file__).resolve().parent
src=P(sys.argv[1]).resolve();cp=P(sys.argv[2]).read_text(encoding='utf-8-sig').strip();tag=sys.argv[3]
if not re.fullmatch(r'[0-9A-Za-z_\.-]{1,30}',tag):raise ValueError("invalid revision")
target=src.with_name('SEU_Bell_3.1-alpha.1_'+tag+'.mrpack')
if target.exists():raise FileExistsError(target)
subprocess.run([sys.executable,'-B','story/build.py','--check'],cwd=base,check=True)
with zipfile.ZipFile(src) as z:
 meta,old_jar=read_pack(z,allow_legacy=True)
 level_name='overrides/saves/SEU_Bell/level.dat'
 level=gzip.decompress(z.read(level_name))
 # Change only the exact stock level name, including its NBT string length.
 def world_title(v):
  title=('九龙湖 · 铃响之前  |  第一卷 '+v).encode('utf8')
  return bytes.fromhex('080009')+b'LevelName'+len(title).to_bytes(2,'big')+title
 for before in ('2.0','2.1','2.1.1','2.2','3.0 创作版'):
  level=level.replace(world_title(before),world_title('3.1 典藏版'),1)
jar=io.BytesIO()
with tempfile.TemporaryDirectory() as td:
 files=sorted((base/'production').rglob('*.java'))
 assert {p.stem for p in files}=={'Bell','BellCinema','CargoPanel','CourseHud','Letters','StudyPanel','CampusLab','TokenCurve','Vaults','Studio','StudioWire','StudioClient','StudioScene','StudioCampaign','StudioScreen','StudioLedger','StudioBadges','GalleryMenu','Collections31','Expedition31','ContactEconomy','ContainerCore','GridInventory','ItemCatalog','MuseumVault'}
 subprocess.run(['javac','-proc:none','-encoding','utf8','-cp',cp,'-d',td,*map(str,files)],check=True)
 with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,6)as z:
  z.write(base/'production/neoforge.mods.toml','META-INF/neoforge.mods.toml')
  for f in files:z.write(f,'META-INF/sources/seu/'+f.relative_to(base/'production').as_posix())
  for d in [P(td),base/'res']:
   for x in sorted(d.rglob('*')):
    if x.is_file():
     if x.suffix=='.json':json.loads(x.read_bytes())
     z.write(x,x.relative_to(d).as_posix())
meta['versionId']='3.1.0-alpha.1' if tag=='26.3' else '3.1.0-alpha.1-'+tag
updates={'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode('utf8'),old_jar:jar.getvalue()}
updates[level_name]=gzip.compress(level,mtime=0)
updates['overrides/saves/SEU_Bell/游玩说明.txt']=(base/'player.txt').read_bytes()
rewrite(src,target,updates,{old_jar:MAIN_JAR})
with zipfile.ZipFile(target)as z:
 read_pack(z)
 assert z.testzip()is None
print(target,hashlib.sha256(target.read_bytes()).hexdigest())
