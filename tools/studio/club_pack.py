"""Place one studio publication in a fresh club pack. Never export a server world."""
import json,os,re,sys,tempfile,zipfile
from pathlib import Path
SAVES="overrides/saves/SEU_Bell/"
DEST=SAVES+"bell-studio/published.json"
INDEX="modrinth.index.json"
def require(ok,message):
    if not ok: raise ValueError(message)

def export(pack,publication,outdir):
    require(pack.is_file() and publication.name=="published.json","请提供基础 mrpack 和工坊导出的 published.json")
    require(0<publication.stat().st_size<=1_000_000,"发布文件大小异常")
    data=publication.read_bytes()
    doc=json.loads(data)
    require(set(doc)=={"schema","release","entries"} and doc["schema"]==1 and
            type(doc["release"]) is int and doc["release"]>=1 and
            isinstance(doc["entries"],list) and len(doc["entries"])<=128,"无法识别的版本")
    fields=set("id x y z face kind item chance title text speaker reward goal prev badge detail quiet hidden".split())
    require(all(isinstance(a,dict) and set(a)==fields and re.fullmatch("[a-f0-9]{32}",a["id"]) for a in doc["entries"]),
            "请使用游戏发布生成的内容")
    with zipfile.ZipFile(pack) as src:
        names=src.namelist()
        require(len(names)==len(set(names)) and INDEX in names and SAVES+"seu-bell.world" in names,"非标准校园整合包")
        require(not any("/bell-studio/" in k or k.endswith(("bell-progress.json","session.lock","bell-previous.json"))
                        or "/players/" in k or "/playerdata/" in k for k in names),"必须使用未经游玩的干净创作版底包")
        meta=json.loads(src.read(INDEX))
        version=meta["versionId"].split("-",1)[0].removesuffix(".0")
        require(version in ("3.0","3.1","3.2") and meta["versionId"]==version+".0-alpha.1" and "overrides/mods/seu-raid-"+version+"-alpha.1.jar" in names,"需要 3.0、3.1 或 3.2 Alpha 1 底包")
        if version=="3.0":require(all(x["item"]<317 for x in doc["entries"]),"新版藏品需要 3.1 或更新的底包")
        world=publication.parent.parent
        if (world/"seu-bell.world").is_file():
            require((version=="3.2")== (world/"bell-fold.world").is_file(),"工坊存档和底包使用的地图不一致，请核对折叠版坐标")
        meta["versionId"]+="-club."+str(doc["release"])
        dest=outdir/("SEU_Bell_"+version+"_club_"+str(doc["release"])+"_26.3.mrpack")
        require(not dest.exists(),"该版本文件已存在，换一个输出目录")
        with tempfile.TemporaryDirectory(dir=outdir) as t:
            candidate=Path(t)/"pack.mrpack"
            with zipfile.ZipFile(candidate,"w",zipfile.ZIP_DEFLATED,6) as target:
                for k in names:
                    target.writestr(k,json.dumps(meta,ensure_ascii=False,indent=2).encode() if k==INDEX else src.read(k))
                target.writestr(DEST,data)
            with zipfile.ZipFile(candidate) as z:
                require(z.testzip() is None and z.read(DEST)==data,"成品校验失败")
            # Link the completed file atomically. An existing release is never replaced.
            os.link(candidate,dest)
    return dest
if __name__=="__main__":
    if len(sys.argv)!=3:raise SystemExit("python club_pack.py 底包.mrpack 存档目录/bell-studio/published.json")
    print(export(Path(sys.argv[1]),Path(sys.argv[2]),Path.cwd()))
