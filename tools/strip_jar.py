# 第三方 Fabric jar 改成只编译用的副本：只留类和 fabric.mod.json（去掉访问扩展器、内嵌 jar、mixin 登记），
# 清掉清单里 Loom 版本那几行（Loom 1.10 拒收更新的 Loom 出的 jar）。
# 用法：strip_jar.py <输出目录> <jar> [<jar> ...]，输出名在原名后加 -compile
import json
import os
import sys
import zipfile

drop_manifest = ("Fabric-Loom-Version", "Fabric-Loom-Mixin-Remap-Type", "Fabric-Gradle-Version",
                 "Fabric-Tiny-Remapper-Version", "Fabric-Mixin-Compile-Extensions-Version")
out_dir = sys.argv[1]
os.makedirs(out_dir, exist_ok=True)
for src in sys.argv[2:]:
    base = os.path.basename(src)[:-4]
    dst = os.path.join(out_dir, base + "-compile.jar")
    kept = 0
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            name = info.filename
            if name.endswith("/"):
                continue
            if name == "META-INF/MANIFEST.MF":
                lines = zin.read(name).decode("utf-8", "replace").splitlines()
                lines = [l for l in lines if not l.startswith(drop_manifest)]
                zout.writestr(name, "\r\n".join(lines) + "\r\n")
                continue
            if name == "fabric.mod.json":
                meta = json.loads(zin.read(name).decode("utf-8"), strict=False)
                for key in ("accessWidener", "jars", "mixins"):
                    meta.pop(key, None)
                zout.writestr(name, json.dumps(meta, indent=2))
                continue
            if name.endswith(".class"):
                zout.writestr(info, zin.read(name))
                kept += 1
    print(dst, kept)
