package com.securedata.security;

import com.securedata.core.DatabaseManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public class SQLExecutor {
    private static final Logger logger = LoggerFactory.getLogger(SQLExecutor.class);
    
    private final DatabaseManager dbManager;
    private final SQLValidator validator;
    
    public SQLExecutor(DatabaseManager dbManager) {
        this.dbManager = dbManager;
        this.validator = new SQLValidator();
    }
    
    public ExecutionResult execute(String sql) {
        ExecutionResult result = new ExecutionResult();
        
        try {
            SQLValidator.SQLValidationResult validation = validator.validate(sql);
            
            if (!validation.isValid()) {
                result.setSuccess(false);
                result.setErrorMessage(validation.getMessage());
                logger.warn("SQL验证失败: " + validation.getMessage());
                return result;
            }
            
            if (validation.getWarning() != null) {
                result.setWarning(validation.getWarning());
            }
            
            String sqlToExecute = validation.getNormalizedSQL() != null 
                ? validation.getNormalizedSQL() 
                : sql;
            
            DatabaseManager.SQLResult dbResult = dbManager.executeQuery(sqlToExecute);
            
            result.setSuccess(true);
            result.setHasResultSet(dbResult.isHasResultSet());
            result.setColumns(dbResult.getColumns());
            result.setRows(dbResult.getRows());
            result.setAffectedRows(dbResult.getAffectedRows());
            result.setExecutionTime(dbResult.getExecutionTime());
            result.setMessage(dbResult.getMessage());
            
            logger.info("SQL执行成功: " + validation.getOperationType() + 
                       ", 耗时: " + dbResult.getExecutionTime() + "ms");
            
        } catch (SQLException e) {
            result.setSuccess(false);
            result.setErrorMessage("SQL执行错误: " + e.getMessage());
            logger.error("SQL执行失败", e);
        } catch (Exception e) {
            result.setSuccess(false);
            result.setErrorMessage("执行异常: " + e.getMessage());
            logger.error("执行异常", e);
        }
        
        return result;
    }
    
    public List<String> getAvailableTables() {
        try {
            return dbManager.getTables();
        } catch (SQLException e) {
            logger.error("获取表列表失败", e);
            return null;
        }
    }
    
    public List<Map<String, String>> getTableSchema(String tableName) {
        try {
            return dbManager.getTableInfo(tableName);
        } catch (SQLException e) {
            logger.error("获取表结构失败: " + tableName, e);
            return null;
        }
    }
    
    public static class ExecutionResult {
        private boolean success;
        private boolean hasResultSet;
        private List<String> columns;
        private List<Map<String, Object>> rows;
        private int affectedRows;
        private long executionTime;
        private String message;
        private String errorMessage;
        private String warning;
        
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
        
        public String getWarning() {
            return warning;
        }
        
        public void setWarning(String warning) {
            this.warning = warning;
        }
    }
}
