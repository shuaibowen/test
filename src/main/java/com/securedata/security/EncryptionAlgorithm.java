package com.securedata.security;

public enum EncryptionAlgorithm {
    AES("AES", "AES对称加密算法", 256),
    SM4("SM4", "国密SM4对称加密算法", 128);
    
    private final String name;
    private final String description;
    private final int keySize;
    
    EncryptionAlgorithm(String name, String description, int keySize) {
        this.name = name;
        this.description = description;
        this.keySize = keySize;
    }
    
    public String getName() {
        return name;
    }
    
    public String getDescription() {
        return description;
    }
    
    public int getKeySize() {
        return keySize;
    }
}
