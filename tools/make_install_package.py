#!/usr/bin/env python3
"""把编译好的模组 jar、Fabric API 前置和安装说明打成一个安装包，输出到 dist/。

用法：python3 tools/make_install_package.py
依赖：build/libs 下已经有本轮编好的 jar；dist/ 下放着 fabric-api 的原始 jar。

包内只放两样东西：模组本体 jar、Fabric API jar，外加一份安装说明。
不额外附带任何脚本（r24 的包就是这样，保持干净）。
"""
import pathlib
import re
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
STAGE = ROOT / "tools" / "install_package"
DIST = ROOT / "dist"
# 版本号直接从 gradle.properties 读，免得每轮忘了改这里打出一个旧版本的包
VERSION = re.search(r"^mod_version=(.+)$",
                    (ROOT / "gradle.properties").read_text(encoding="utf-8"),
                    re.MULTILINE).group(1).strip()
JAR_NAME = f"JINZAI_timely_advance-Fabric-1.20.1-{VERSION}.jar"
FABRIC_API = "fabric-api-0.92.13+1.20.1.jar"
OUT = DIST / f"JINZAI_timely_advance-Fabric-1.20.1-{VERSION}-安装包.zip"


def main():
    jar = ROOT / "build" / "libs" / JAR_NAME
    api = DIST / FABRIC_API
    for path in (jar, api, STAGE / "安装说明.txt"):
        if not path.exists():
            raise SystemExit(f"缺少文件：{path}")

    DIST.mkdir(exist_ok=True)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as zf:
        zf.write(jar, JAR_NAME)
        zf.write(api, FABRIC_API)
        # 安装说明里写死的 jar 名换成这一轮的实际文件名，免得每轮手工改
        readme = (STAGE / "安装说明.txt").read_text(encoding="utf-8")
        readme = re.sub(r"JINZAI_timely_advance-Fabric-1\.20\.1-[\w.\-]+\.jar", JAR_NAME, readme)
        zf.writestr("安装说明.txt", readme)
    print(f"已生成 {OUT.relative_to(ROOT)}（{OUT.stat().st_size // 1024} KB）")


if __name__ == "__main__":
    main()
