# DuckDB安全数据桌面应用

基于DuckDB的离线数据加密安全解决方案，支持Windows和Linux系统。

## 功能特性

- **数据安全加密**: 使用AES-256或国密SM4算法对数据库进行加密
- **用户身份绑定**: 每个用户有唯一身份标识，防止未授权访问
- **自动加解密**: 应用启动时自动解密，关闭时自动加密
- **跨平台支持**: 支持Win7 32位、Win10 64位、麒麟Linux
- **SQL支持**: 支持自定义SQL增删改查操作
- **风险控制**: 内置SQL风险校验，阻止危险操作
- **绿色免安装**: 无需安装，下载即用

## 系统要求

- Java 8 或更高版本
- Windows 7/8/10/11 或 Linux (麒麟等)
- 至少4GB内存

## 快速开始

### 1. Windows系统

双击运行 `start.bat` 启动应用

### 2. Linux系统

```bash
chmod +x start.sh
./start.sh
```

### 3. 打包加密数据库

```bash
# 创建加密包
java -cp "lib/*:duckdb-secure-desktop-1.0.0.jar" \
     com.securedata.util.DatabasePackager \
     create data.duckdb USER001 mydata.duckdb.enc

# 解压加密包
java -cp "lib/*:duckdb-secure-desktop-1.0.0.jar" \
     com.securedata.util.DatabasePackager \
     extract mydata.duckdb.enc ./output
```

## 目录结构

```
duckdb-secure-desktop/
├── start.bat                    # Windows启动脚本
├── start.sh                     # Linux启动脚本
├── duckdb-secure-desktop-*.jar  # 主程序
├── lib/                         # 依赖库
├── resources/
│   └── duckdb-extensions/       # DuckDB扩展
│       ├── win32/              # Windows 32位
│       ├── win64/              # Windows 64位
│       └── kylin/              # 麒麟Linux
├── data.duckdb.enc             # 加密数据库文件
└── README.md
```

## SQL支持

支持的SQL操作:
- SELECT 查询
- INSERT 插入
- UPDATE 更新
- DELETE 删除

禁止的操作:
- DROP TABLE
- TRUNCATE
- ALTER TABLE
- GRANT/REVOKE
- CREATE DATABASE

## 技术架构

- **数据库**: DuckDB + OpenSSL扩展
- **加密算法**: AES-256 / SM4
- **UI框架**: Swing
- **依赖注入**: Bouncy Castle

## 版本信息

- 版本: 1.0.0
- 构建日期: 2024

## 许可证

专有软件 - 仅限授权用户使用
