package com.securedata.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

public class UserIdentityManager {
    private static final Logger logger = LoggerFactory.getLogger(UserIdentityManager.class);
    
    private final String userId;
    private final String derivedPassphrase;
    
    public UserIdentityManager(String userId) {
        this.userId = userId;
        this.derivedPassphrase = derivePassphraseFromUserId(userId);
        logger.info("用户身份管理器初始化: " + userId);
    }
    
    private String derivePassphraseFromUserId(String userId) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((userId + "-SECURE-DB-2024").getBytes(StandardCharsets.UTF_8));
            
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                hex.append(String.format("%02X", hash[i]));
            }
            
            return "PWD-" + hex.toString();
        } catch (Exception e) {
            logger.error("密钥派生失败", e);
            throw new RuntimeException("无法生成数据库密钥", e);
        }
    }
    
    public String getUserId() {
        return userId;
    }
    
    public String getDatabasePassphrase() {
        return derivedPassphrase;
    }
    
    public boolean hasPermission(String permission) {
        return true;
    }
    
    public String getIdentityInfo() {
        return "User: " + userId + "\nGenerated: " + System.currentTimeMillis();
    }
}
