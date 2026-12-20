"""Set up an isolated SEU Bell Studio server from the club release. Python 3.11+."""
from __future__ import annotations

import argparse
import concurrent.futures
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import tomllib
import urllib.request
import zipfile

NEO = "26.3.0.119"
MC = "26.3"
USERAGENT = "SEUBellStudio/3.0 (https://github.com/Le-Poete/seu-jiulonghu-bell)"
INSTALLER = (
    f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{NEO}/neoforge-{NEO}-installer.jar",
    "e8faa215141e2441a03b256b6307560e5abc82ac627b476101cd578a9fab45b632d801824963bb3baff07e30ce61320fb10eab594e99ca9e2a99df1b8bad7dd5",
)
SERVER = (
    "https://piston-data.mojang.com/v1/objects/33680f5f2ac32864d6d7cf5e56a705fdb3e05f4c/server.jar",
    "b72752ccbf9be62d4ec6aa9c7c2f53c6842a8f1eb0ce418256150f5993abea65f859af7d7c30df12c5a1f2831250458df06831e1db10501015501452ad260968",
)
WORLDEDIT = (
    "https://cdn.modrinth.com/data/1u6JkXh5/versions/ByRNkO83/worldedit-mod-7.4.6.jar",
    "3bc4fbf2ee36746f54dc036283b3ded3f17fd91991eaa1ead76b0861aa902cd7ffbc0962db0065d8690e46d1c4890847ebe97ee0b4e36a979b41168c30586ee4",
)
SERVER_MODS = {
    "easy_npc", "easy_npc_config_ui", "ferritecore", "fiw_bosses", "lithium", "lootr",
    "mcwdoors", "mcwfurnitures", "mcwlights", "mobchampions", "modonomicon",
    "sophisticatedbackpacks", "sophisticatedcore", "sophisticatedstorage",
}
CONFIG = """\
server-ip=127.0.0.1
server-port=25586
online-mode=true
enable-rcon=false
enable-query=false
white-list=true
enforce-whitelist=true
motd=SEU Bell Studio
level-name=SEU_Bell
gamemode=adventure
force-gamemode=false
spawn-protection=0
max-players=8
view-distance=8
simulation-distance=6
"""
NO_WINDOW = getattr(subprocess, "CREATE_NO_WINDOW", 0)


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def run_java(exe, params, cwd, foreground=False):
    # No shell expansion. Only an explicit 'run' gets an interactive console.
    return subprocess.run([str(exe), *map(str, params)], cwd=cwd,
                          creationflags=0 if foreground else NO_WINDOW, check=True)


def java():
    local = Path(os.getenv("APPDATA","."))/".minecraft/runtime/java-runtime-epsilon/bin/java.exe"
    home = Path(os.getenv("JAVA_HOME",".")) / "bin" / ("java.exe" if os.name == "nt" else "java")
    for item in (home, local, shutil.which("java")):
        if item and Path(item).is_file():
            rv = subprocess.run([str(item), "-version"], capture_output=True, creationflags=NO_WINDOW)
            if re.search(rb'version "25(?:\.|")', rv.stdout + rv.stderr):
                return Path(item).resolve()
    raise ValueError("需要 Java 25。请把 JAVA_HOME 设为 Java 25 所在目录。")


def sha(path, algorithm="sha512"):
    with path.open("rb") as f:
        return hashlib.file_digest(f, algorithm).hexdigest()


def obtain(file, url, digest, cached=None, offline=False):
    algorithm = {40: "sha1", 128: "sha512"}[len(digest)]
    file.parent.mkdir(parents=True, exist_ok=True)
    if file.exists():
        require(sha(file, algorithm) == digest, f"已有文件校验失败 {file}")
        return
    if cached and cached.is_file() and sha(cached, algorithm) == digest:
        shutil.copyfile(cached, file)
        return
    require(not offline, f"本地缺少 {file.name}")
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": USERAGENT})
            with urllib.request.urlopen(request, timeout=60) as response:
                require(response.url.startswith("https://"), f"下载源无效 {file.name}")
                payload = response.read()
            require(hashlib.new(algorithm, payload).hexdigest() == digest, f"下载校验失败 {file.name}")
            with file.open("xb") as f:
                f.write(payload)
            return
        except OSError:
            if attempt == 2:
                raise
            time.sleep(2 + attempt * 2)


def child(base, name):
    path = (base/name).resolve()
    require(path.is_relative_to(base) and path != base, "文件路径越界")
    return path


def install_runtime(base, java_bin, args):
    lib = base / "libraries"
    install = base / "installer"
    installer = install / f"neoforge-{NEO}-installer.jar"
    bundle = lib / f"net/minecraft/server/{MC}/server-{MC}.jar"
    cached = args.cache
    print("准备 Minecraft 服务端与 NeoForge …", flush=True)
    obtain(installer, *INSTALLER, cached and cached/"neoinst.jar", args.offline)
    obtain(bundle, *SERVER, cached and cached/"server.jar", args.offline)
    with zipfile.ZipFile(installer) as z:
        profile = json.loads(z.read("install_profile.json"))
        require(profile["version"] == "neoforge-"+NEO, "安装器版本错误")
        require(profile["minecraft"] == MC, "游戏版本错误")
        patch = install / "patches.lzma"
        patch.write_bytes(z.read(profile["data"]["BINPATCH"]["server"].lstrip("/")))
        libs = [l["downloads"]["artifact"] for l in profile["libraries"]]
        installer_tool, = [l for l in libs if l["path"].endswith("-fatjar.jar")]
        def library(artifact):
            rel = artifact["path"]
            cache = cached and cached/"libraries"/rel
            obtain(child(lib, rel), artifact["url"], artifact["sha1"], cache, args.offline)
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
            list(pool.map(library, libs))
        # Reproduce exactly the pinned NeoForge server processor commands.
        patched = lib / f"net/neoforged/minecraft-server-patched/{NEO}/minecraft-server-patched-{NEO}.jar"
        patched.parent.mkdir(exist_ok=True, parents=True)
        fields = {"ROOT": str(base), "INSTALLER": str(installer), "MINECRAFT_JAR": str(bundle),
                  "PATCHED": str(patched), "BINPATCH": str(patch)}
        for proc in profile["processors"]:
            if "server" in proc.get("sides", ["server"]):
                require(proc["jar"].endswith(":4.0.17:fatjar"), "未知处理器")
                run_java(java_bin, ["-jar", lib / installer_tool["path"],
                                    *[a.format_map(fields) for a in proc["args"]]], base)
    (base/"user_jvm_args.txt").write_text("-Xms1G\n-Xmx4G\n--enable-native-access=ALL-UNNAMED\n", encoding="ascii")
    verify_runtime(base)


def arguments(base):
    os_name = "win" if os.name == "nt" else "unix"
    return Path(f"libraries/net/neoforged/neoforge/{NEO}/{os_name}_args.txt")


def verify_runtime(base):
    lines = (base/arguments(base)).read_text("utf8").splitlines()
    paths = lines[lines.index("-classpath")+1].strip().split(os.pathsep)
    for path in paths:
        require(child(base, path).is_file(), f"运行库缺失 {path}")
    patched = base / f"libraries/net/neoforged/minecraft-server-patched/{NEO}/minecraft-server-patched-{NEO}.jar"
    with zipfile.ZipFile(patched) as z:
        require("net/minecraft/server/Main.class" in z.namelist(), "服务端缺失")
    print(f"已校验 {len(paths)} 个服务端类路径项", flush=True)


def mod_id(p):
    with zipfile.ZipFile(p) as z:
        mods = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode("utf8"))["mods"]
        return mods[0]["modId"]


def install_content(base, pack, args):
    world = base / "SEU_Bell"
    mods = base / "mods"
    require(not world.exists() and not mods.exists(), "安装需要新目录")
    mods.mkdir()
    prefix = "overrides/saves/SEU_Bell/"
    with zipfile.ZipFile(pack) as z:
        index = json.loads(z.read("modrinth.index.json"))
        require(index["dependencies"].get("minecraft") == MC and
                index["dependencies"].get("neoforge") == NEO, "游戏或加载器版本错误")
        require(index["versionId"].startswith("3."), "请使用创作工坊 3.x 整合包")
        names = z.namelist()
        require(len(names) == len(set(names)), "整合包内出现同名文件")
        for k in ("seu-bell.world", "level.dat"):
            require(prefix+k in names, "缺少校园存档标记或 level.dat")
        require(not any(n.startswith(prefix) and ("bell-progress" in n or n.endswith("session.lock")
                      or "/players/" in n) for n in names), "只能使用发行版新档")
        core, = [n for n in names if re.fullmatch(r"overrides/mods/seu-raid-[a-zA-Z0-9._-]+\.jar", n)]
        for n in names:
            if n.endswith("/"):
                continue
            if n == core or n.startswith("overrides/config/"):
                folder = mods if n == core else base/"config"
                target = child(folder, n.split("/", 2)[2])
            elif n.startswith(prefix):
                target = child(world, n[len(prefix):])
            else:
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            with target.open("xb") as f:
                f.write(z.read(n))
    require(mod_id(mods/Path(core).name) == "seuraid", "校园核心模组 ID 错误")
    def download(entry):
        rel = entry["path"]
        require(re.fullmatch(r"mods/[A-Za-z0-9_.+-]+\.jar", rel), "模组路径无效")
        if rel.startswith(("mods/sodium-", "mods/xaeroworldmap-")):
            return
        url = entry["downloads"][0]
        require(url.startswith("https://cdn.modrinth.com/data/"), "模组下载源与锁定包不符")
        cache = args.mods and args.mods/Path(rel).name
        obtain(child(base, rel), url, entry["hashes"]["sha512"], cache, args.offline)
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(download, index["files"]))
    if args.worldedit:
        worldedit = Path(WORLDEDIT[0]).name
        obtain(mods/worldedit, *WORLDEDIT, args.mods and args.mods/worldedit, args.offline)
    expected = SERVER_MODS | {"seuraid"} | ({"worldedit"} if args.worldedit else set())
    jars = sorted(mods.glob("*.jar"))
    ids = {mod_id(f) for f in jars}
    require(len(jars) == len(expected) and ids == expected, f"模组清单差异 {ids ^ expected}")
    hashes = {f.name:sha(f) for f in jars}
    manifest = dict(version=index["versionId"], minecraft=MC, neoforge=NEO, mods=hashes)
    (base/"studio-lock.json").write_text(json.dumps(manifest,indent=2)+"\n", encoding="utf8")
    (base/"server.properties").write_text(CONFIG, encoding="ascii")
    (world/"bell-studio").mkdir(exist_ok=True)
    (world/"bell-studio/editors.txt").touch(exist_ok=True)
    print(f"已导入新世界、模组配置和 {len(jars)} 个服务端模组", flush=True)


def verify(base):
    verify_runtime(base)
    lock = json.loads((base/"studio-lock.json").read_bytes())
    require({p.name:sha(p) for p in (base/"mods").glob("*.jar")} == lock["mods"], "模组与本次安装清单不符")
    require((base/"SEU_Bell/seu-bell.world").is_file(), "缺少校园世界")
    props = (base/"server.properties").read_text("latin-1").splitlines()
    for rule in ("level-name=SEU_Bell", "server-ip=127.0.0.1", "online-mode=true",
                 "white-list=true", "enable-rcon=false", "enable-query=false"):
        rows = [ln for ln in props if ln.lstrip().startswith(rule.split("=")[0]+"=")]
        require(rows == [rule], f"需要本地开发配置 {rule}")
    print("已核对创作服模组、世界与本机设置。", flush=True)


def launch(base, java_bin, init=False):
    verify(base)
    params = ["@user_jvm_args.txt", "@"+arguments(base).as_posix()]
    eula = base / "eula.txt"
    if init:
        # NeoForge 26.3.0.119 exits 1 when vanilla stops at the first EULA check.
        # Accept only that precise result and keep the JVM diagnostics.
        require(not eula.exists(), "仅允许在新服务器上初始化")
        log = base / "studio-init.log"
        with log.open("xb") as f:
            rc = subprocess.run([str(java_bin), *params, "--initSettings"], cwd=base,
                                creationflags=NO_WINDOW, stdout=f, stderr=subprocess.STDOUT).returncode
        notes = log.read_text("utf8", errors="replace")
        require(rc in (0,1) and "You need to agree to the EULA" in notes and
                "eula=false" in eula.read_text("ascii").splitlines() and
                " - seuraid (jar(" in notes and "/ERROR]" not in notes,
                f"服务端预检未通过。详情见 {log}")
        return
    require(eula.is_file() and "eula=true" in eula.read_text("utf8").splitlines(),
            f"尚未收到服务器所有者的协议确认。请阅读 https://www.minecraft.net/eula 和 {eula}")
    run_java(java_bin, params + ["nogui"], base, foreground=True)


def main():
    parser = argparse.ArgumentParser(description="九龙湖 · 创作服务器")
    parser.add_argument("action", choices=["setup","check","run"])
    parser.add_argument("pack", type=Path, nargs="?", help="社团发行的 3.x mrpack")
    parser.add_argument("--dir", type=Path, default=Path("SEU_Studio"))
    parser.add_argument("--mods", type=Path, help="可选的本地模组缓存目录")
    parser.add_argument("--worldedit", action="store_true", help="同时安装 WorldEdit 7.4.6")
    parser.add_argument("--cache", type=Path, help="可选的本地安装缓存目录")
    parser.add_argument("--offline",action="store_true",help="仅从指定缓存安装依赖")
    args = parser.parse_args()
    base = args.dir.resolve()
    if args.action == "check":
        return verify(base)
    exe = java()
    if args.action == "run":
        return launch(base, exe)
    require(args.pack and args.pack.is_file(), "请提供 3.x 整合包文件路径")
    require(not base.exists(), f"已有目录 {base}。请为 --dir 指定一个新目录，或使用 check 检查已有安装。")
    with zipfile.ZipFile(args.pack) as z:
        require(json.loads(z.read("modrinth.index.json"))["versionId"].startswith("3."), "需要 3.x 整合包")
    base.mkdir(parents=True, exist_ok=False)
    install_runtime(base, exe, args)
    install_content(base, args.pack, args)
    launch(base, exe, init=True)
    require((base/"eula.txt").is_file(), "初始化未生成 eula.txt。请查看 logs/latest.log")
    print("初始化结束。请自行阅读 Minecraft EULA，确认后再手动开服。")
    print("https://www.minecraft.net/eula")
    print(base/"eula.txt")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile, subprocess.CalledProcessError) as err:
        sys.exit(f"创作服准备失败　{err}")
