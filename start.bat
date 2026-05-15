@echo off
chcp 65001 > nul
setlocal

echo ==========================================
echo  安全数据桌面应用启动器
echo ==========================================
echo.

set "APP_DIR=%~dp0"
set "LIB_DIR=%APP_DIR%lib"
set "EXT_DIR=%APP_DIR%resources\duckdb-extensions"
set "DB_FILE=%APP_DIR%data.duckdb.enc"

if not exist "%DB_FILE%" (
    echo 错误: 未找到加密数据库文件 data.duckdb.enc
    echo 请确保数据库文件位于应用程序目录
    pause
    exit /b 1
)

set "CLASSPATH=%APP_DIR%duckdb-secure-desktop-1.0.0.jar"

for %%F in ("%LIB_DIR%\*.jar") do (
    set "CLASSPATH=!CLASSPATH!;%%F"
)

echo 检测系统信息...
java -version 2>&1 | find "version" > nul
if errorlevel 1 (
    echo 错误: 未检测到Java运行环境
    echo 请安装Java 8或更高版本
    pause
    exit /b 1
)

echo.
echo 正在启动应用...
echo.

java -cp "%CLASSPATH%" ^
     -Duser.dir="%APP_DIR%" ^
     -Dfile.encoding=UTF-8 ^
     com.securedata.desktop.MainApplication

if errorlevel 1 (
    echo.
    echo 应用启动失败，请检查日志
    pause
)

endlocal
