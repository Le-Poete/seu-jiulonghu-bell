"""Build a new local 3.1 .mrpack after updating dialogue or reward data.
From the maintenance directory: python team_update.py PATH_TO_INPUT.mrpack revision
"""
from pathlib import Path as P
import hashlib,json,sys,io,subprocess,zipfile,re
base=P(__file__).resolve().parent
MAIN_JAR='overrides/mods/seu-raid-3.1-alpha.1.jar'
def read_pack(z,allow_legacy=False):
 names=z.namelist()
 if len(names)!=len(set(names)):raise ValueError('整合包内存在同名文件')
 meta=json.loads(z.read('modrinth.index.json'))
 versions={'3.1.0':MAIN_JAR}
 if allow_legacy:versions['3.0.0']='overrides/mods/seu-raid-3.0-alpha.1.jar'
 if allow_legacy:versions['2.2.0']='overrides/mods/seu-raid-2.2.jar'
 if allow_legacy:versions['2.1.1']='overrides/mods/seu-raid-2.1.1.jar'
 if allow_legacy:versions['2.1.0']='overrides/mods/seu-raid-2.1.jar'
 if allow_legacy:versions['2.0.0']='overrides/mods/seu-raid-2.0.jar'
 jar=versions.get(meta['versionId'].split('-',1)[0])
 jars=[k for k in names if k.startswith('overrides/mods/seu-raid-') and k.endswith('.jar')]
 if not jar or jars!=[jar]:raise ValueError('请提供只含一个对应主模组的整合包，支持版本 '+', '.join(versions))
 if meta['dependencies']!=dict(minecraft='26.3',neoforge='26.3.0.119') or len(meta['files'])!=16:
  raise ValueError('整合包的游戏版本或依赖不匹配')
 if any(k.endswith('/bell-progress.json') for k in names):raise ValueError('不能使用含个人进度的整合包')
 return meta,jar
def rewrite(data,path,files,rename=None):
 rename=rename or {}
 with zipfile.ZipFile(data)as source:
  names=source.namelist()
  if not (files.keys()|rename.keys())<=set(names):raise ValueError('待替换文件不存在')
  if len({rename.get(k,k) for k in names})!=len(names):raise ValueError('替换将产生重名文件')
  with zipfile.ZipFile(path,'w',zipfile.ZIP_DEFLATED,6)as dest:
   for z in source.infolist():
    key=z.filename
    dest.writestr(rename.get(key,z),files[key] if key in files else source.read(z))
def main():
 src=P(sys.argv[1]).resolve();tag=sys.argv[2]
 if not re.fullmatch(r'[0-9A-Za-z_\.-]{1,30}',tag):raise ValueError("请用数字或英文字母作为修订号")
 target=src.with_name('SEU_Bell_3.1-alpha.1_'+tag+'.mrpack')
 if target.exists():raise FileExistsError(target)
 with zipfile.ZipFile(src)as z:
  meta,name=read_pack(z)
  old=z.read(name)
 subprocess.run([sys.executable,'-B','story/build.py'],cwd=base,check=True)
 files={k:(base/'res'/k).read_bytes()for k in ['quests.json']}
 with zipfile.ZipFile(io.BytesIO(old))as jar:
  previous=json.loads(jar.read('quests.json'))
  new=json.loads(files['quests.json'])
  assert [(q['id'],q['prev'],q['category'],bool(q.get('choice')))for q in previous]==[(q['id'],q['prev'],q['category'],bool(q.get('choice')))for q in new], '这次更改了任务结构，需要单独验证旧档'
 buf=io.BytesIO();rewrite(io.BytesIO(old),buf,files)
 meta['versionId']='3.1.0-alpha.1-'+tag
 rewrite(src,target,{'modrinth.index.json':json.dumps(meta,ensure_ascii=False,indent=2).encode('utf8'),name:buf.getvalue()})
 with zipfile.ZipFile(target)as z:assert z.testzip()is None
 print(target,hashlib.sha256(target.read_bytes()).hexdigest())
if __name__=='__main__':main()

