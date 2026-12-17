# 津仔的交通灯：与时俱进（JINZAI Traffic Lights: Timely Advance）

[简体中文](README_CN.md) | [English](README.md)

Minecraft 1.20.1 · Fabric 的交通灯扩展模组，是 **JINZAI Traffic Lights（津仔的交通灯）** 的附属模组。
它提供一批自定义交通指示灯、按相位自动切换的交通灯控制盒、过街按钮，以及读秒、黄闪等功能。

> 本代码由 AI 辅助生成，美术资源为 CrazyJINZAI 原创绘制。

## 环境要求

| 项目 | 版本 |
| --- | --- |
| Minecraft | 1.20.1 |
| 加载器 | Fabric Loader 0.16.x |
| Java | 17 及以上 |
| 前置模组 | Fabric API、JINZAI Traffic Lights |

## 安装

1. 在 Releases 页面下载最新版的 `JINZAI_timely_advance-Fabric-1.20.1-*.jar`；
2. 把模组本体和前置模组（Fabric API、JINZAI Traffic Lights）一起放进游戏的 `mods` 文件夹；
3. 启动游戏。

## 玩法简介

- **自定义指示灯**：圆盘、左转、直行、右转、掉头、人行道、自行车道、公交车道、四灯式、五灯式、双组合、读秒、提示语等多种图案，以及横型、竖型等形态；支持红、黄、绿灯和红闪、绿闪、黄闪。
- **交通灯控制盒**：设置 2 / 3 / 4 个相位，每个相位分别填写绿灯、黄灯的秒数，也可以选过街模式。控制盒里还能开关内置倒计时、红灯最后 5 秒闪烁、红灯最后 5 秒亮起黄灯、绿灯最后 5 秒不闪烁、黄闪模式等。
- **交通灯调试棒**：右键控制盒开始绑定，再右键指示灯或过街按钮完成绑定。
- **交通灯扳手**：装饰模式下调整指示灯的图案、形态和读秒；相位模式下调整指示灯属于第几个相位。
- **过街按钮**：绑定到控制盒后使用。
- **黄闪模式**：在控制盒主界面的相位选项里选「黄闪」，所有灯位一律黄闪；绿灯和黄灯秒数框全部不可改，切回其他相位后恢复。

## 从源码构建

需要 JDK 17 和 Gradle 8.x（本仓库没有包含 Gradle Wrapper）：

```bash
gradle build
```

构建完成后，模组 jar 位于 `build/libs/`。

## 目录结构

- `src/main/java` — 模组源码
- `src/main/resources` — 模型、贴图、语言文件、合成表等资源
- `tools/` — 生成资源和打包用的辅助脚本

## 素材与版权

本模组里的全部方块模型、模型贴图与物品贴图（`src/main/resources/assets/jinzai_timely_advance/` 下的模型和贴图文件）均为作者 CrazyJINZAI 原创绘制，没有使用其他模组或素材站的现成素材。
这些素材与代码一样随本仓库以 MIT 许可证一并发布，可用于学习、修改、二次发布，保留版权声明即可。

## AI 辅助生成声明

本代码由 AI 辅助生成，美术资源为 CrazyJINZAI 原创绘制。

## 许可证

本模组以 [MIT 许可证](LICENSE) 开源。
Fabric API、Minecraft 及 Fabric 加载器等第三方组件遵循各自的许可证。
