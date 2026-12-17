#!/usr/bin/env python3
"""打一个干净的「GitHub / CurseForge 源码发布包」。

用法：python3 tools/make_github_package.py
输出：dist/JINZAI_timely_advance-GitHub发布包-<版本>.zip

包里只有模组源码、资源、tools 素材脚本，以及 LICENSE / README /
.gitignore / 构建配置；平台临时文件、旧安装包、第三方 jar 都不带。
"""
import pathlib
import re
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
DIST = ROOT / "dist"

VERSION = re.search(r"^mod_version=(.+)$",
                    (ROOT / "gradle.properties").read_text(encoding="utf-8"),
                    re.MULTILINE).group(1).strip()

# 根目录下要带上的文件
ROOT_FILES = ["LICENSE", "README.md", "README_EN.md", ".gitignore",
              "build.gradle", "settings.gradle", "gradle.properties"]
# 要整个带上的目录
DIRS = ["src", "tools"]
# 这些文件名/目录不打包
SKIP_NAMES = {"ref_preview"}
SKIP_SUFFIXES = {".jar", ".zip", ".class", ".pyc"}
SKIP_DIRS = {"__pycache__", ".git", ".gradle", "build", "dist", "run", "logs"}

PACK_NAME = f"JINZAI_timely_advance-GitHub发布包-{VERSION}"
STAGE = f"JINZAI_timely_advance/"


def collect() -> list[tuple[pathlib.Path, str]]:
    items: list[tuple[pathlib.Path, str]] = []
    for name in ROOT_FILES:
        p = ROOT / name
        if p.is_file():
            items.append((p, name))
    for d in DIRS:
        for p in sorted((ROOT / d).rglob("*")):
            if not p.is_file():
                continue
            rel = p.relative_to(ROOT)
            # 目录部分（跳过最外层 src / tools）有命中就不打包
            if set(rel.parts[:-1]) & (SKIP_DIRS | SKIP_NAMES):
                continue
            if p.name in SKIP_NAMES or p.suffix.lower() in SKIP_SUFFIXES:
                continue
            items.append((p, rel.as_posix()))
    return items


def main() -> None:
    DIST.mkdir(exist_ok=True)
    out = DIST / f"{PACK_NAME}.zip"
    items = collect()

    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for path, arc in items:
            zf.write(path, STAGE + arc)

    print(f"文件数 : {len(items)}")
    print(f"输出   : {out.relative_to(ROOT)}"
          f"  ({out.stat().st_size / 1024:.0f} KB)")


if __name__ == "__main__":
    main()
