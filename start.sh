#!/bin/bash

echo "=========================================="
echo "  安全数据桌面应用启动器 (Linux)"
echo "=========================================="
echo ""

APP_DIR="$(cd "$(dirname "$0")" && pwd)"
LIB_DIR="$APP_DIR/lib"
EXT_DIR="$APP_DIR/resources/duckdb-extensions"
DB_FILE="$APP_DIR/data.duckdb.enc"

if [ ! -f "$DB_FILE" ]; then
    echo "错误: 未找到加密数据库文件 data.duckdb.enc"
    echo "请确保数据库文件位于应用程序目录"
    read -p "按Enter键退出..."
    exit 1
fi

if ! command -v java &> /dev/null; then
    echo "错误: 未检测到Java运行环境"
    echo "请安装OpenJDK 8或更高版本"
    read -p "按Enter键退出..."
    exit 1
fi

echo "检测到Java版本:"
java -version 2>&1 | head -1
echo ""

CLASSPATH="$APP_DIR/duckdb-secure-desktop-1.0.0.jar"

if [ -d "$LIB_DIR" ]; then
    for jar in "$LIB_DIR"/*.jar; do
        if [ -f "$jar" ]; then
            CLASSPATH="$CLASSPATH:$jar"
        fi
    done
fi

echo "正在启动应用..."
echo ""

cd "$APP_DIR"

java -cp "$CLASSPATH" \
     -Duser.dir="$APP_DIR" \
     -Dfile.encoding=UTF-8 \
     com.securedata.desktop.MainApplication

if [ $? -ne 0 ]; then
    echo ""
    echo "应用启动失败，请检查日志"
fi

read -p "按Enter键退出..."
