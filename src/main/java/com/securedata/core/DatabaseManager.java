package com.securedata.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DatabaseManager {
    private static final Logger logger = LoggerFactory.getLogger(DatabaseManager.class);
    
    private final PlatformDetector.PlatformInfo platformInfo;
    private Connection connection;
    private String loadedExtensionPath;
    
    public DatabaseManager(PlatformDetector.PlatformInfo platformInfo) {
        this.platformInfo = platformInfo;
    }
    
    public void loadDatabase(Path databasePath) throws Exception {
        logger.info("正在加载数据库: " + databasePath);
        
        if (!databasePath.toFile().exists()) {
            throw new RuntimeException("数据库文件不存在: " + databasePath);
        }
        
        loadDuckDBExtensions();
        
        String jdbcUrl = buildJdbcUrl(databasePath);
        
        try {
            connection = DriverManager.getConnection(jdbcUrl);
            logger.info("数据库连接成功");
            
            DatabaseMetaData metaData = connection.getMetaData();
            logger.info("数据库产品: " + metaData.getDatabaseProductName());
            logger.info("数据库版本: " + metaData.getDatabaseProductVersion());
        } catch (SQLException e) {
            logger.error("数据库连接失败", e);
            throw new RuntimeException("无法连接到数据库: " + e.getMessage(), e);
        }
    }
    
    private void loadDuckDBExtensions() throws Exception {
        String extensionPath = resolveExtensionPath();
        File extDir = new File(extensionPath);
        
        if (!extDir.exists()) {
            logger.warn("扩展目录不存在: " + extensionPath + "，跳过扩展加载");
            return;
        }
        
        loadedExtensionPath = extensionPath;
        logger.info("扩展路径: " + extensionPath);
    }
    
    private String resolveExtensionPath() {
        String userDir = System.getProperty("user.dir");
        return userDir + File.separator + platformInfo.getResourcePath();
    }
    
    private String buildJdbcUrl(Path databasePath) {
        StringBuilder url = new StringBuilder();
        url.append("jdbc:duckdb:");
        url.append(databasePath.toAbsolutePath().toString());
        
        if (loadedExtensionPath != null) {
            url.append("?encryption=true");
        }
        
        return url.toString();
    }
    
    public SQLResult executeQuery(String sql) throws SQLException {
        if (connection == null || connection.isClosed()) {
            throw new RuntimeException("数据库连接未建立或已关闭");
        }
        
        logger.info("执行SQL查询: " + truncateSql(sql));
        
        long startTime = System.currentTimeMillis();
        
        try (Statement stmt = connection.createStatement()) {
            boolean hasResultSet = stmt.execute(sql);
            
            SQLResult result = new SQLResult();
            result.setExecutionTime(System.currentTimeMillis() - startTime);
            
            if (hasResultSet) {
                ResultSet rs = stmt.getResultSet();
                result.setColumns(extractColumnInfo(rs));
                result.setRows(extractRows(rs));
                result.setAffectedRows(-1);
                result.setHasResultSet(true);
                rs.close();
            } else {
                int updateCount = stmt.getUpdateCount();
                result.setAffectedRows(updateCount);
                result.setHasResultSet(false);
                result.setMessage("影响行数: " + updateCount);
            }
            
            result.setSuccess(true);
            logger.info("SQL执行成功，耗时: " + result.getExecutionTime() + "ms");
            
            return result;
        } catch (SQLException e) {
            logger.error("SQL执行失败: " + e.getMessage());
            SQLResult result = new SQLResult();
            result.setSuccess(false);
            result.setErrorMessage(e.getMessage());
            result.setExecutionTime(System.currentTimeMillis() - startTime);
            throw e;
        }
    }
    
    private List<String> extractColumnInfo(ResultSet rs) throws SQLException {
        List<String> columns = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        
        for (int i = 1; i <= metaData.getColumnCount(); i++) {
            columns.add(metaData.getColumnLabel(i));
        }
        
        return columns;
    }
    
    private List<Map<String, Object>> extractRows(ResultSet rs) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();
        
        while (rs.next()) {
            Map<String, Object> row = new HashMap<>();
            
            for (int i = 1; i <= columnCount; i++) {
                String columnName = metaData.getColumnLabel(i);
                Object value = rs.getObject(i);
                row.put(columnName, value);
            }
            
            rows.add(row);
        }
        
        return rows;
    }
    
    private String truncateSql(String sql) {
        if (sql.length() > 100) {
            return sql.substring(0, 100) + "...";
        }
        return sql;
    }
    
    public List<String> getTables() throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        List<String> tables = new ArrayList<>();
        
        try (ResultSet rs = metaData.getTables(null, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) {
                tables.add(rs.getString("TABLE_NAME"));
            }
        }
        
        return tables;
    }
    
    public List<Map<String, String>> getTableInfo(String tableName) throws SQLException {
        DatabaseMetaData metaData = connection.getMetaData();
        List<Map<String, String>> columns = new ArrayList<>();
        
        try (ResultSet rs = metaData.getColumns(null, null, tableName, null)) {
            while (rs.next()) {
                Map<String, String> column = new HashMap<>();
                column.put("name", rs.getString("COLUMN_NAME"));
                column.put("type", rs.getString("TYPE_NAME"));
                column.put("size", rs.getString("COLUMN_SIZE"));
                column.put("nullable", rs.getString("IS_NULLABLE"));
                columns.add(column);
            }
        }
        
        return columns;
    }
    
    public boolean testConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.createStatement().execute("SELECT 1");
                return true;
            }
        } catch (Exception e) {
            logger.error("连接测试失败", e);
        }
        return false;
    }
    
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                logger.info("数据库连接已关闭");
            }
        } catch (SQLException e) {
            logger.error("关闭数据库连接时出错", e);
        }
    }
    
    public static class SQLResult {
        private boolean success;
        private boolean hasResultSet;
        private List<String> columns;
        private List<Map<String, Object>> rows;
        private int affectedRows;
        private long executionTime;
        private String message;
        private String errorMessage;
        
        public boolean isSuccess() {
            return success;
        }
        
        public void setSuccess(boolean success) {
            this.success = success;
        }
        
        public boolean isHasResultSet() {
            return hasResultSet;
        }
        
        public void setHasResultSet(boolean hasResultSet) {
            this.hasResultSet = hasResultSet;
        }
        
        public List<String> getColumns() {
            return columns;
        }
        
        public void setColumns(List<String> columns) {
            this.columns = columns;
        }
        
        public List<Map<String, Object>> getRows() {
            return rows;
        }
        
        public void setRows(List<Map<String, Object>> rows) {
            this.rows = rows;
        }
        
        public int getAffectedRows() {
            return affectedRows;
        }
        
        public void setAffectedRows(int affectedRows) {
            this.affectedRows = affectedRows;
        }
        
        public long getExecutionTime() {
            return executionTime;
        }
        
        public void setExecutionTime(long executionTime) {
            this.executionTime = executionTime;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
        
        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }
    }
}
