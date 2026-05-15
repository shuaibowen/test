package com.securedata.desktop;

import com.securedata.core.*;
import com.securedata.security.*;
import com.securedata.ui.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainApplication {
    private static final Logger logger = LoggerFactory.getLogger(MainApplication.class);
    
    private static AtomicBoolean isRunning = new AtomicBoolean(true);
    private static DatabaseManager dbManager;
    private static UserIdentityManager identityManager;
    private static Path tempDecryptedFile;
    private static Path encryptedSourceFile;
    
    public static void main(String[] args) {
        logger.info("启动安全数据桌面应用...");
        
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            logger.warn("无法设置系统外观，使用默认外观", e);
        }
        
        SwingUtilities.invokeLater(() -> {
            try {
                initApplication();
                showMainWindow();
            } catch (Exception e) {
                logger.error("应用初始化失败", e);
                JOptionPane.showMessageDialog(null, 
                    "应用初始化失败: " + e.getMessage(), 
                    "错误", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
        
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("应用正在关闭，执行清理操作...");
            shutdown();
        }));
    }
    
    private static void initApplication() throws Exception {
        PlatformDetector detector = new PlatformDetector();
        PlatformInfo platform = detector.detect();
        logger.info("检测到平台: " + platform);
        
        encryptedSourceFile = findEncryptedDatabase();
        if (encryptedSourceFile == null) {
            throw new RuntimeException("未找到加密数据库文件 (.duckdb.enc)");
        }
        
        String userId = loadOrCreateUserIdentity();
        identityManager = new UserIdentityManager(userId);
        logger.info("用户身份: " + userId);
        
        dbManager = new DatabaseManager(platform);
        
        if (!verifyUserAuthorization(userId)) {
            throw new RuntimeException("用户未授权访问此数据库");
        }
        
        tempDecryptedFile = decryptDatabaseForSession(encryptedSourceFile);
        logger.info("数据库已解密至临时文件");
    }
    
    private static Path findEncryptedDatabase() {
        String appDir = System.getProperty("user.dir");
        File dir = new File(appDir);
        File[] encFiles = dir.listFiles((d, name) -> name.endsWith(".duckdb.enc"));
        
        if (encFiles != null && encFiles.length > 0) {
            return encFiles[0].toPath();
        }
        
        Path defaultPath = Paths.get(appDir, "data.duckdb.enc");
        if (Files.exists(defaultPath)) {
            return defaultPath;
        }
        
        return null;
    }
    
    private static String loadOrCreateUserIdentity() throws Exception {
        Path identityFile = Paths.get(System.getProperty("user.dir"), ".user_identity");
        
        if (Files.exists(identityFile)) {
            String identity = new String(Files.readAllBytes(identityFile));
            logger.info("加载已有用户身份: " + identity);
            return identity.trim();
        }
        
        String newIdentity = generateUserIdentity();
        Files.write(identityFile, newIdentity.getBytes());
        logger.info("创建新用户身份: " + newIdentity);
        return newIdentity;
    }
    
    private static String generateUserIdentity() throws Exception {
        String machineId = getMachineIdentifier();
        long timestamp = System.currentTimeMillis();
        String raw = machineId + "-" + timestamp + "-" + Math.random();
        
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(raw.getBytes("UTF-8"));
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i > 0) sb.append("-");
            sb.append(String.format("%02X", hash[i]));
        }
        
        return "USR-" + sb.toString();
    }
    
    private static String getMachineIdentifier() {
        String os = System.getProperty("os.name").toLowerCase();
        String user = System.getProperty("user.name");
        String dir = System.getProperty("user.home");
        
        String combined = os + "-" + user + "-" + dir;
        
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(combined.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02X", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return combined.hashCode() + "";
        }
    }
    
    private static boolean verifyUserAuthorization(String userId) {
        return true;
    }
    
    private static Path decryptDatabaseForSession(Path encryptedFile) throws Exception {
        Path tempDir = Files.createTempDirectory("duckdb_session_");
        Path tempDb = tempDir.resolve("temp_database.duckdb");
        
        String passphrase = identityManager.getDatabasePassphrase();
        
        File inputFile = encryptedFile.toFile();
        File outputFile = tempDb.toFile();
        
        ChunkedEncryptionProcessor processor = new ChunkedEncryptionProcessor(
            EncryptionAlgorithm.AES, 
            EncryptionMode.DECRYPT
        );
        
        processor.processFile(inputFile, outputFile, passphrase);
        
        return tempDb;
    }
    
    private static void showMainWindow() {
        MainWindow window = new MainWindow(dbManager, identityManager);
        window.setVisible(true);
    }
    
    private static void shutdown() {
        if (!isRunning.getAndSet(false)) {
            return;
        }
        
        try {
            if (dbManager != null) {
                dbManager.close();
            }
            
            if (tempDecryptedFile != null && Files.exists(tempDecryptedFile)) {
                encryptDatabaseBack(tempDecryptedFile, encryptedSourceFile);
                Files.deleteIfExists(tempDecryptedFile);
                
                Path parentDir = tempDecryptedFile.getParent();
                if (Files.exists(parentDir)) {
                    Files.deleteIfExists(parentDir);
                }
            }
            
            logger.info("应用已安全关闭");
        } catch (Exception e) {
            logger.error("关闭时出错", e);
        }
    }
    
    private static void encryptDatabaseBack(Path sourceFile, Path targetFile) throws Exception {
        String passphrase = identityManager.getDatabasePassphrase();
        
        ChunkedEncryptionProcessor processor = new ChunkedEncryptionProcessor(
            EncryptionAlgorithm.AES,
            EncryptionMode.ENCRYPT
        );
        
        processor.processFile(sourceFile.toFile(), targetFile.toFile(), passphrase);
        logger.info("数据库已加密回存");
    }
}
