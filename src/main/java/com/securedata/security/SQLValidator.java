package com.securedata.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.regex.Pattern;

public class SQLValidator {
    private static final Logger logger = LoggerFactory.getLogger(SQLValidator.class);
    
    private static final Set<String> ALLOWED_KEYWORDS = new HashSet<>(Arrays.asList(
        "SELECT", "INSERT", "UPDATE", "DELETE", "CREATE", "DROP", "ALTER", 
        "FROM", "WHERE", "AND", "OR", "NOT", "IN", "BETWEEN", "LIKE",
        "ORDER", "BY", "GROUP", "HAVING", "LIMIT", "OFFSET",
        "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "ON",
        "AS", "DISTINCT", "COUNT", "SUM", "AVG", "MIN", "MAX",
        "UNION", "INTERSECT", "EXCEPT", "CASE", "WHEN", "THEN", "ELSE", "END",
        "NULL", "IS", "TRUE", "FALSE", "VALUES", "SET", "INTO",
        "TABLE", "INDEX", "VIEW", "DATABASE", "SCHEMA"
    ));
    
    private static final Set<String> DANGEROUS_PATTERNS = new HashSet<>(Arrays.asList(
        "DROP", "TRUNCATE", "ALTER", "CREATE", "GRANT", "REVOKE",
        "EXEC", "EXECUTE", "xp_", "sp_", "--", "/*", "*/"
    ));
    
    private static final Pattern COMMENT_PATTERN = Pattern.compile(
        "(--.*?$)|(/\\*.*?\\*/)", 
        Pattern.CASE_INSENSITIVE | Pattern.MULTILINE | Pattern.DOTALL
    );
    
    private static final Pattern SEMICOLON_INJECTION = Pattern.compile(";\\s*\\w+");
    
    private static final int MAX_QUERY_LENGTH = 100000;
    private static final int MAX_RESULT_ROWS = 10000;
    
    private final Map<String, List<String>> tablePermissions;
    
    public SQLValidator() {
        this.tablePermissions = new HashMap<>();
    }
    
    public SQLValidationResult validate(String sql) {
        SQLValidationResult result = new SQLValidationResult();
        
        if (sql == null || sql.trim().isEmpty()) {
            result.setValid(false);
            result.setMessage("SQL语句不能为空");
            return result;
        }
        
        sql = sql.trim();
        
        if (sql.length() > MAX_QUERY_LENGTH) {
            result.setValid(false);
            result.setMessage("SQL语句过长，最大允许长度: " + MAX_QUERY_LENGTH);
            return result;
        }
        
        String normalizedSql = normalizeSQL(sql);
        
        String cleanedSql = removeComments(sql);
        if (!cleanedSql.equals(sql)) {
            result.setWarning("检测到并移除了SQL注释");
        }
        
        if (containsSQLInjection(cleanedSql)) {
            result.setValid(false);
            result.setMessage("检测到潜在的SQL注入攻击");
            return result;
        }
        
        if (containsDangerousOperations(cleanedSql)) {
            result.setValid(false);
            result.setMessage("禁止执行危险操作（DROP/TRUNCATE/ALTER/GRANT等）");
            return result;
        }
        
        String operationType = detectOperationType(normalizedSql);
        result.setOperationType(operationType);
        
        if (!validatePermissions(normalizedSql, operationType)) {
            result.setValid(false);
            result.setMessage("当前用户无权执行此操作");
            return result;
        }
        
        result.setValid(true);
        result.setMessage("SQL验证通过");
        result.setNormalizedSQL(normalizedSql);
        
        logger.info("SQL验证通过: " + operationType);
        
        return result;
    }
    
    private String normalizeSQL(String sql) {
        return sql.replaceAll("\\s+", " ")
                  .replaceAll("\\(\\s+", "(")
                  .replaceAll("\\s+\\)", ")")
                  .trim();
    }
    
    private String removeComments(String sql) {
        return COMMENT_PATTERN.matcher(sql).replaceAll(" ");
    }
    
    private boolean containsSQLInjection(String sql) {
        if (SEMICOLON_INJECTION.matcher(sql).find()) {
            return true;
        }
        
        String lowerSql = sql.toLowerCase();
        if (lowerSql.contains("union select") && !isSafeUnionSelect(sql)) {
            return true;
        }
        
        return false;
    }
    
    private boolean isSafeUnionSelect(String sql) {
        int unionCount = countOccurrences(sql.toLowerCase(), "union");
        int selectCount = countOccurrences(sql.toLowerCase(), "select");
        
        return selectCount <= unionCount + 1;
    }
    
    private int countOccurrences(String str, String sub) {
        int count = 0;
        int idx = 0;
        while ((idx = str.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }
    
    private boolean containsDangerousOperations(String sql) {
        String upperSql = sql.toUpperCase();
        
        for (String pattern : DANGEROUS_PATTERNS) {
            if (upperSql.contains(pattern)) {
                logger.warn("检测到危险关键字: " + pattern);
                return true;
            }
        }
        
        return false;
    }
    
    private String detectOperationType(String sql) {
        String upper = sql.toUpperCase().trim();
        
        if (upper.startsWith("SELECT")) {
            return "SELECT";
        } else if (upper.startsWith("INSERT")) {
            return "INSERT";
        } else if (upper.startsWith("UPDATE")) {
            return "UPDATE";
        } else if (upper.startsWith("DELETE")) {
            return "DELETE";
        } else {
            return "OTHER";
        }
    }
    
    private boolean validatePermissions(String sql, String operationType) {
        return true;
    }
    
    public void grantTablePermission(String userId, String tableName, String operation) {
        String key = userId + ":" + tableName;
        tablePermissions.computeIfAbsent(key, k -> new ArrayList<>()).add(operation);
        logger.info("授权: " + key + " -> " + operation);
    }
    
    public void revokeTablePermission(String userId, String tableName, String operation) {
        String key = userId + ":" + tableName;
        List<String> perms = tablePermissions.get(key);
        if (perms != null) {
            perms.remove(operation);
        }
    }
    
    public static class SQLValidationResult {
        private boolean valid;
        private String message;
        private String operationType;
        private String normalizedSQL;
        private String warning;
        
        public boolean isValid() {
            return valid;
        }
        
        public void setValid(boolean valid) {
            this.valid = valid;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
        
        public String getOperationType() {
            return operationType;
        }
        
        public void setOperationType(String operationType) {
            this.operationType = operationType;
        }
        
        public String getNormalizedSQL() {
            return normalizedSQL;
        }
        
        public void setNormalizedSQL(String normalizedSQL) {
            this.normalizedSQL = normalizedSQL;
        }
        
        public String getWarning() {
            return warning;
        }
        
        public void setWarning(String warning) {
            this.warning = warning;
        }
    }
}
