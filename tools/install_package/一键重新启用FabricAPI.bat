@echo off
chcp 936 >nul
title 津仔的交通灯 - 重新启用 Fabric API
cd /d "%~dp0"
setlocal enabledelayedexpansion

echo ==========================================
echo   津仔的交通灯：与时俱进
echo   一键重新启用 Fabric API
echo ==========================================
echo 当前文件夹：
echo   %CD%
echo.

set /a COUNT=0
for %%f in (fabric-api-*.jar.disabled) do (
    set "TARGET=%%~nf"
    ren "%%f" "!TARGET!" 2>nul
    if exist "!TARGET!" (
        echo [成功] 已启用 !TARGET!
        set /a COUNT+=1
    ) else (
        echo [失败] 改不了名：%%f - 文件可能正被别的程序占用
    )
)

if "!COUNT!"=="0" (
    echo [提示] 这个文件夹里没找到被禁用的 fabric-api。
    echo        可能已经启用了，或者这里不是 mods 文件夹。
) else (
    echo.
    echo [完成] 一共启用了 !COUNT! 个 Fabric API 文件。
)

echo.
echo ---- 这个文件夹里其他被禁用的模组 ----
set /a OTHERS=0
for %%f in (*.jar.disabled) do (
    echo   %%f
    set /a OTHERS+=1
)
if "!OTHERS!"=="0" echo   ^(没有其他被禁用的模组^)
echo.
echo 上面这些如果也要用，同样把文件名末尾的 .disabled 删掉即可。
echo 比如交通灯本体 JINZAI_Trafficlights 想要的话也要一起启用。
echo 改完重新启动游戏。
echo.
pause
