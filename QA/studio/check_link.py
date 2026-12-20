from pathlib import Path
import os,subprocess,sys
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'/'studio'))
import studio_server as studio
d=Path(sys.argv[1]).resolve()
exe=studio.java()
cp=(d/studio.arguments(d)).read_text("utf8").splitlines()
libs=cp[cp.index("-classpath")+1].strip().split(os.pathsep)
paths=[d/f for f in libs]+list(d.glob('libraries/net/neoforged/minecraft-server-patched/*/*.jar'))+list(d.glob('libraries/net/neoforged/neoforge/*/*-universal.jar'))+list(d.glob('mods/*.jar'))
assert all(x.is_file() for x in paths)
cp=os.pathsep.join(str(x) for x in paths)
root=Path(__file__).resolve().parent
(root/'signatures.args').write_text('"-Xverify:all"\n"-cp"\n"'+cp.replace("\\","/")+'"\n"VerifyLink.java"\n"'+str(next(d.glob('mods/seu-raid-*.jar'))).replace("\\","/")+'"\nCargoPanel\nLetters\nStudyPanel\nCourseHud\nBellCinema\nStudioScreen\nStudioClient\n'+'\n'.join(sys.argv[2:]),encoding='utf8')
studio.run_java(exe,["@signatures.args"],root)
