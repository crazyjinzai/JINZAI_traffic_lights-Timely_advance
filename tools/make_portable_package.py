#!/usr/bin/env python3
"""把「和加载器无关、可以直接搬去别的工程」的那部分代码与资源打成一个 zip。

用法：python3 tools/make_portable_package.py
输出：dist/JINZAI_timely_advance-可搬部分-<版本>.zip

搬的内容：
  1) src/main/java/cn/blockforge/generated/mtrd74f/ 里 19 个不碰加载器的类
     （排除 TrafficLightMod / TrafficLightClient / SignalNetworking /
       SignalClientNetworking 这 4 个）
  2) src/main/resources 里除 fabric.mod.json 以外的全部资源（580 个文件）
  3) tools/ 下的贴图模型生成脚本（可选，运行模组用不到）
  4) 一份 移植说明.md，写清怎么接、还差哪些要补
"""
import pathlib
import re
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
DIST = ROOT / "dist"
SRC = ROOT / "src" / "main" / "java" / "cn" / "blockforge" / "generated" / "mtrd74f"
RES = ROOT / "src" / "main" / "resources"
TOOLS = ROOT / "tools"

VERSION = re.search(r"^mod_version=(.+)$",
                    (ROOT / "gradle.properties").read_text(encoding="utf-8"),
                    re.MULTILINE).group(1).strip()

# 这 4 个类和加载器（Fabric）直接绑定，不搬，留给接手的人按新加载器重写
LOADER_BOUND = {
    "TrafficLightMod.java",        # 模组入口 + 方块/物品/方块实体的注册
    "TrafficLightClient.java",     # 客户端入口 + 渲染器注册
    "SignalNetworking.java",       # 服务端网络包
    "SignalClientNetworking.java", # 客户端网络包
}

# 这些是本地预览/参考用的素材，不随包发
TOOLS_SKIP_DIRS = {"ref_preview", "src_models"}

PACK_NAME = f"JINZAI_timely_advance-可搬部分-{VERSION}"
STAGE = f"{PACK_NAME}/"


def add_file(zf: zipfile.ZipFile, path: pathlib.Path, arcname: str) -> None:
    zf.write(path, STAGE + arcname)


def main() -> None:
    DIST.mkdir(exist_ok=True)
    out = DIST / f"{PACK_NAME}.zip"

    java_files = sorted(p for p in SRC.glob("*.java") if p.name not in LOADER_BOUND)
    res_files = sorted(p for p in RES.rglob("*")
                       if p.is_file() and p != RES / "fabric.mod.json")
    tool_files = sorted(p for p in TOOLS.rglob("*")
                        if p.is_file()
                        and p.suffix == ".py"
                        and not (set(p.relative_to(TOOLS).parts) & TOOLS_SKIP_DIRS)
                        and p.name != "make_portable_package.py")

    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        # 1) Java
        for p in java_files:
            add_file(zf, p, p.relative_to(ROOT).as_posix())
        # 2) 资源
        for p in res_files:
            add_file(zf, p, p.relative_to(ROOT).as_posix())
        # 3) 生成脚本
        for p in tool_files:
            add_file(zf, p, p.relative_to(ROOT).as_posix())
        # 4) 移植说明
        zf.writestr(STAGE + "移植说明.md", README_TEMPLATE.replace("{VERSION}", VERSION))

    print(f"Java 类      : {len(java_files)}")
    print(f"资源文件     : {len(res_files)}")
    print(f"生成脚本     : {len(tool_files)}")
    print(f"输出         : {out.relative_to(ROOT)}"
          f"  ({out.stat().st_size / 1024:.0f} KB)")


README_TEMPLATE = """# 津仔交通灯 · 及时推进 —— 可搬部分（{VERSION}）

这个包里的东西**不依赖 Fabric**，换到 Forge、NeoForge、Architectury 工程里
基本是整包复制、改包名就能接着用。这个目录的结构和原工程一模一样，
直接覆盖到新工程的根目录即可。

## 包里有什么

```
src/main/java/cn/blockforge/generated/mtrd74f/   ← 19 个 Java 类
src/main/resources/assets/jinzai_timely_advance/  ← 567 个文件（贴图、模型、方块状态、语言）
src/main/resources/data/jinzai_timely_advance/    ← 10 个文件（掉落表、配方）
src/main/resources/data/jinzai_traffic_lights/    ← 2 个文件（往「津仔的交通灯」的方块标签里补条目）
src/main/resources/pack.mcmeta                    ← 资源包版本声明
tools/*.py                                        ← 生成贴图和模型用的 Python 脚本（可选，运行时用不到）
```

19 个类的分工：

| 类 | 干什么的 |
| --- | --- |
| `SignalPlateBlock` / `SignalPlateBlockEntity` | 灯板方块本体 |
| `SignalControllerBlock` / `SignalControllerBlockEntity` | 控制器方块本体 |
| `CrossingButtonBlock` / `CrossingButtonBlockEntity` | 行人过街按钮 |
| `SignalPlateItem` / `SignalWandItem` / `SignalWrenchItem` | 三个物品（灯板、设置棒、扳手） |
| `SignalShapes` | 方块碰撞箱/形状 |
| `CountdownLens` / `CountdownRange` / `CountdownPlateRenderer` | 倒计时读数、显示范围、渲染 |
| `PlateColour` / `PlateForm` / `PlatePattern` | 灯板的颜色、形态、图案枚举 |
| `PlateConfigScreen` / `ControllerConfigScreen` / `ControllerSettingsScreen` | 三个配置界面 |

## 搬过去以后要补的 5 件事

只有这几处和加载器有关，本来就得按新加载器重写：

1. **模组入口**：原来的 `TrafficLightMod`（方块/物品/方块实体的注册）和
   `TrafficLightClient`（渲染器注册）。新工程按自己的写法重写一遍，
   `fabric.mod.json` 里的入口点指向这两个类的写法可以当参考。
2. **注册方式**：Fabric 用的是 `Registry.register(...)`，Forge/NeoForge 用
   `DeferredRegister`。名字和属性照抄原来的就行。
3. **网络包**：原来的 `SignalNetworking` / `SignalClientNetworking` 是 Fabric 的
   自定义网络包。Forge 用 `SimpleChannel`，Architectury 用 `NetworkManager`。
4. **配置界面**：三个 `*Screen` 都是纯客户端代码，里面没用 Fabric 的类，
   换加载器时只要跟着入口类注册一下就行。
5. **模组元数据**：`fabric.mod.json` 没有放进包里。新工程要写自己的
   `mods.toml` / `neoforge.mods.toml`。原来的元数据里值得照抄的是：
   - 模组 id：`jinzai_timely_advance`
   - 名字：JINZAI_timely_advance
   - 作者：CrazyJINZAI，协议：MIT
   - 目标版本：Minecraft 1.20.1，Java 17

## 必须有的前置

- Minecraft 1.20.1（资源格式、方块状态写法都是 1.20.1 的）
- 本体系「津仔的交通灯」（模组 id：`jinzai_traffic_lights`）——资源里有两个标签文件是往它
  的方块标签里补条目的

## 注意

- 包名 `cn.blockforge.generated.mtrd74f` 换成自己的只是改名，改成别的包名时记得
  同步改 Java 里的 `package` 声明和资源里的引用。
- 资源目录名 `jinzai_timely_advance` 对应模组 id，如果换了模组 id，这个目录名也要一起换。
"""


if __name__ == "__main__":
    main()
