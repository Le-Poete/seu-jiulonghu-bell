from pathlib import Path as P
import tempfile,subprocess,zipfile,sys,os,io,hashlib,re,json
from team_update import rewrite
base=P(__file__).resolve().parent
src=P(sys.argv[1]).resolve();cp=P(sys.argv[2]).read_text(encoding='utf-8-sig').strip();tag=sys.argv[3]
if not re.fullmatch(r'[0-9A-Za-z_\.-]{1,30}',tag):raise ValueError("invalid revision")
target=src.with_name('SEU_Bell_2.0_'+tag+'.mrpack')
if target.exists():raise FileExistsError(target)
subprocess.run([sys.executable,'-B','story/build.py','--check'],cwd=base,check=True)
with zipfile.ZipFile(src) as z:
 meta=json.loads(z.read('modrinth.index.json'))
 assert meta['dependencies']==dict(minecraft='26.3',neoforge='26.3.0.119')
 assert len(meta['files'])==16 and 'overrides/mods/seu-raid-2.0.jar' in z.namelist()
jar=io.BytesIO()
with tempfile.TemporaryDirectory() as td:
 files=list((base/'production').glob('*.java'))
 assert len(files)==6 and not any(p.name=='TestClient.java'for p in files)
 subprocess.run(['javac','-proc:none','-encoding','utf8','-cp',cp,'-d',td,*map(str,files)],check=True)
 with zipfile.ZipFile(jar,'w',zipfile.ZIP_DEFLATED,6)as z:
  z.write(base/'production/neoforge.mods.toml','META-INF/neoforge.mods.toml')
  for f in files:z.write(f,'META-INF/sources/seu/'+f.name)
  for d in [P(td),base/'res']:
   for x in sorted(d.rglob('*')):
    if x.is_file():
     if x.suffix=='.json':json.loads(x.read_bytes())
     z.write(x,x.relative_to(d).as_posix())
meta['versionId']='2.0.0-'+tag
rewrite(src,target,{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode('utf8'),'overrides/mods/seu-raid-2.0.jar':jar.getvalue()})
with zipfile.ZipFile(target)as z:assert z.testzip()is None
print(target,hashlib.sha256(target.read_bytes()).hexdigest())
