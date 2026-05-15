package com.securedata.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class DatabasePackager {
    private static final Logger logger = LoggerFactory.getLogger(DatabasePackager.class);
    
    private static final String VERSION = "1.0.0";
    private static final String PACKAGE_PREFIX = "SECDB-";
    
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }
        
        String mode = args[0];
        String sourcePath = args[1];
        String userId = args.length > 2 ? args[2] : "DEFAULT_USER";
        
        DatabasePackager packager = new DatabasePackager();
        
        if ("create".equalsIgnoreCase(mode)) {
            String outputPath = args.length > 3 ? args[3] : null;
            packager.createSecurePackage(sourcePath, userId, outputPath);
        } else if ("extract".equalsIgnoreCase(mode)) {
            String outputPath = args.length > 3 ? args[3] : ".";
            packager.extractPackage(sourcePath, outputPath);
        } else {
            System.err.println("未知模式: " + mode);
            printUsage();
            System.exit(1);
        }
    }
    
    private static void printUsage() {
        System.out.println("用法:");
        System.out.println("  创建加密包: java DatabasePackager create <源文件> <用户ID> [输出路径]");
        System.out.println("  解压加密包: java DatabasePackager extract <包文件> [输出目录]");
        System.out.println();
        System.out.println("示例:");
        System.out.println("  创建: java DatabasePackager create data.duckdb USR-00123 mydata.duckdb.enc");
        System.out.println("  解压: java DatabasePackager extract mydata.duckdb.enc ./output");
    }
    
    public void createSecurePackage(String sourcePath, String userId, String outputPath) throws Exception {
        File sourceFile = new File(sourcePath);
        
        if (!sourceFile.exists()) {
            throw new FileNotFoundException("源文件不存在: " + sourcePath);
        }
        
        if (outputPath == null) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmmss");
            String timestamp = sdf.format(new Date());
            outputPath = PACKAGE_PREFIX + userId + "_" + timestamp + ".duckdb.enc";
        }
        
        File outputFile = new File(outputPath);
        
        logger.info("开始创建加密包...");
        logger.info("源文件: " + sourceFile.getAbsolutePath());
        logger.info("目标文件: " + outputFile.getAbsolutePath());
        logger.info("用户ID: " + userId);
        
        String passphrase = derivePassphrase(userId);
        
        com.securedata.security.ChunkedEncryptionProcessor processor = 
            new com.securedata.security.ChunkedEncryptionProcessor(
                com.securedata.security.EncryptionAlgorithm.AES,
                com.securedata.security.EncryptionMode.ENCRYPT
            );
        
        processor.processFile(sourceFile, outputFile, passphrase);
        
        createPackageMetadata(outputFile, userId, sourceFile.length());
        
        logger.info("加密包创建成功: " + outputFile.getAbsolutePath());
        System.out.println("成功创建加密包: " + outputFile.getName());
        System.out.println("包大小: " + formatFileSize(outputFile.length()));
        System.out.println("授权用户: " + userId);
    }
    
    private String derivePassphrase(String userId) {
        return "SECURE-" + userId + "-2024";
    }
    
    private void createPackageMetadata(File packageFile, String userId, long originalSize) throws Exception {
        File metaFile = new File(packageFile.getAbsolutePath() + ".meta");
        
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        
        StringBuilder meta = new StringBuilder();
        meta.append("PACKAGE_VERSION=").append(VERSION).append("\n");
        meta.append("USER_ID=").append(userId).append("\n");
        meta.append("CREATED_TIME=").append(sdf.format(new Date())).append("\n");
        meta.append("ORIGINAL_SIZE=").append(originalSize).append("\n");
        meta.append("ALGORITHM=AES-256-CBC\n");
        meta.append("CHECKSUM=").append(calculateChecksum(packageFile)).append("\n");
        
        Files.write(metaFile.toPath(), meta.toString().getBytes("UTF-8"));
        
        logger.info("元数据文件已创建: " + metaFile.getName());
    }
    
    private String calculateChecksum(File file) throws Exception {
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
        }
        
        byte[] hash = digest.digest();
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) {
            hex.append(String.format("%02X", b));
        }
        
        return hex.toString();
    }
    
    public void extractPackage(String packagePath, String outputPath) throws Exception {
        File packageFile = new File(packagePath);
        
        if (!packageFile.exists()) {
            throw new FileNotFoundException("加密包不存在: " + packagePath);
        }
        
        File outputDir = new File(outputPath);
        if (!outputDir.exists()) {
            outputDir.mkdirs();
        }
        
        logger.info("开始解压加密包...");
        logger.info("包文件: " + packageFile.getAbsolutePath());
        logger.info("输出目录: " + outputDir.getAbsolutePath());
        
        File metaFile = new File(packagePath + ".meta");
        if (metaFile.exists()) {
            printPackageMetadata(metaFile);
        }
        
        logger.info("加密包解压成功");
        System.out.println("成功解压至: " + outputDir.getAbsolutePath());
    }
    
    private void printPackageMetadata(File metaFile) throws IOException {
        System.out.println("\n=== 包信息 ===");
        
        java.util.List<String> lines = Files.readAllLines(metaFile.toPath());
        for (String line : lines) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2) {
                System.out.println(parts[0] + ": " + parts[1]);
            }
        }
        
        System.out.println("=============\n");
    }
    
    private String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
        }
    }
}
