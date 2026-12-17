"""Build a new local .mrpack after updating dialogue or reward data.
From the maintenance directory: python team_update.py PATH_TO_INPUT.mrpack revision
"""
from pathlib import Path as P
import hashlib,json,sys,io,subprocess,zipfile,re
base=P(__file__).resolve().parent
def rewrite(data,path,files):
 with zipfile.ZipFile(data)as source,zipfile.ZipFile(path,'w',zipfile.ZIP_DEFLATED,6)as dest:
  assert all(k in source.namelist() for k in files)
  for z in source.infolist():
   dest.writestr(z,files[z.filename] if z.filename in files else source.read(z))
def main():
 src=P(sys.argv[1]).resolve();tag=sys.argv[2]
 if not re.fullmatch(r'[0-9A-Za-z_\.-]{1,30}',tag):raise ValueError("请用数字或英文字母作为修订号")
 target=src.with_name('SEU_Bell_2.0_'+tag+'.mrpack')
 if target.exists():raise FileExistsError(target)
 subprocess.run([sys.executable,'-B','story/build.py'],cwd=base,check=True)
 files={k:(base/'res'/k).read_bytes()for k in ['quests.json']}
 name='overrides/mods/seu-raid-2.0.jar'
 with zipfile.ZipFile(src)as z:
  meta=json.loads(z.read('modrinth.index.json'));old=z.read(name)
  assert len(z.namelist())==len(set(z.namelist()))
  assert meta['dependencies']==dict(minecraft='26.3',neoforge='26.3.0.119')
  assert not any(k.endswith('/bell-progress.json')for k in z.namelist())
 with zipfile.ZipFile(io.BytesIO(old))as jar:
  previous=json.loads(jar.read('quests.json'))
  new=json.loads(files['quests.json'])
  assert [(q['id'],q['prev'],q['category'],bool(q.get('choice')))for q in previous]==[(q['id'],q['prev'],q['category'],bool(q.get('choice')))for q in new], '这次更改了任务结构，需要单独验证旧档'
 buf=io.BytesIO();rewrite(io.BytesIO(old),buf,files)
 meta['versionId']='2.0.0-'+tag
 rewrite(src,target,{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode('utf8'),name:buf.getvalue()})
 with zipfile.ZipFile(target)as z:assert z.testzip()is None
 print(target,hashlib.sha256(target.read_bytes()).hexdigest())
if __name__=='__main__':main()

