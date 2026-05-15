package com.securedata.security;

import org.bouncycastle.crypto.BlockCipher;
import org.bouncycastle.crypto.BufferedBlockCipher;
import org.bouncycastle.crypto.engines.AESEngine;
import org.bouncycastle.crypto.engines.SM4Engine;
import org.bouncycastle.crypto.modes.CBCBlockCipher;
import org.bouncycastle.crypto.paddings.PaddedBufferedBlockCipher;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.crypto.params.ParametersWithIV;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public class ChunkedEncryptionProcessor {
    private static final Logger logger = LoggerFactory.getLogger(ChunkedEncryptionProcessor.class);
    
    private static final int DEFAULT_BUFFER_SIZE = 1024 * 1024;
    private static final int KEY_SIZE_BYTES = 32;
    private static final int IV_SIZE_BYTES = 16;
    private static final int CHUNK_SIZE = 64 * 1024;
    
    private final EncryptionAlgorithm algorithm;
    private final EncryptionMode mode;
    
    public ChunkedEncryptionProcessor(EncryptionAlgorithm algorithm, EncryptionMode mode) {
        this.algorithm = algorithm;
        this.mode = mode;
    }
    
    public void processFile(File inputFile, File outputFile, String passphrase) throws Exception {
        logger.info("开始" + (mode == EncryptionMode.ENCRYPT ? "加密" : "解密") + 
                   "文件: " + inputFile.getName() + " -> " + outputFile.getName());
        
        if (!inputFile.exists()) {
            throw new FileNotFoundException("输入文件不存在: " + inputFile);
        }
        
        byte[] derivedKey = deriveKey(passphrase);
        byte[] iv = generateIV();
        
        try (FileInputStream fis = new FileInputStream(inputFile);
             FileOutputStream fos = new FileOutputStream(outputFile)) {
            
            if (mode == EncryptionMode.ENCRYPT) {
                fos.write(iv);
                processStream(fis, fos, derivedKey, iv);
            } else {
                byte[] storedIV = new byte[IV_SIZE_BYTES];
                int ivRead = fis.read(storedIV);
                if (ivRead != IV_SIZE_BYTES) {
                    throw new IOException("无效的加密文件格式");
                }
                processStream(fis, fos, derivedKey, storedIV);
            }
        }
        
        logger.info("文件处理完成，输出大小: " + outputFile.length() + " bytes");
    }
    
    private byte[] deriveKey(String passphrase) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(passphrase.getBytes(StandardCharsets.UTF_8));
        
        byte[] key = new byte[KEY_SIZE_BYTES];
        System.arraycopy(hash, 0, key, 0, KEY_SIZE_BYTES);
        
        return key;
    }
    
    private byte[] generateIV() {
        SecureRandom random = new SecureRandom();
        byte[] iv = new byte[IV_SIZE_BYTES];
        random.nextBytes(iv);
        return iv;
    }
    
    private void processStream(InputStream input, OutputStream output, 
                              byte[] key, byte[] iv) throws Exception {
        
        BufferedBlockCipher cipher = createCipher(key, iv);
        
        byte[] inputBuffer = new byte[CHUNK_SIZE];
        byte[] outputBuffer = new byte[CHUNK_SIZE + 32];
        
        int bytesRead;
        long totalProcessed = 0;
        
        while ((bytesRead = input.read(inputBuffer)) != -1) {
            int outputLength;
            
            if (mode == EncryptionMode.ENCRYPT) {
                outputLength = cipher.processBytes(inputBuffer, 0, bytesRead, outputBuffer, 0);
            } else {
                outputLength = cipher.processBytes(inputBuffer, 0, bytesRead, outputBuffer, 0);
            }
            
            if (outputLength > 0) {
                output.write(outputBuffer, 0, outputLength);
                totalProcessed += outputLength;
                
                if (totalProcessed % (10 * 1024 * 1024) == 0) {
                    logger.info("已处理: " + (totalProcessed / 1024 / 1024) + " MB");
                }
            }
        }
        
        int finalLength = cipher.doFinal(outputBuffer, 0);
        if (finalLength > 0) {
            output.write(outputBuffer, 0, finalLength);
        }
    }
    
    private BufferedBlockCipher createCipher(byte[] key, byte[] iv) {
        BlockCipher engine;
        
        switch (algorithm) {
            case SM4:
                engine = new SM4Engine();
                break;
            case AES:
            default:
                engine = new AESEngine();
                break;
        }
        
        CBCBlockCipher cbcCipher = new CBCBlockCipher(engine);
        BufferedBlockCipher cipher = new PaddedBufferedBlockCipher(cbcCipher);
        
        ParametersWithIV params = new ParametersWithIV(new KeyParameter(key), iv);
        cipher.init(mode == EncryptionMode.ENCRYPT, params);
        
        return cipher;
    }
    
    public static String generateSecurePassphrase() throws Exception {
        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(256, new SecureRandom());
        SecretKey secretKey = keyGen.generateKey();
        
        return bytesToHex(secretKey.getEncoded());
    }
    
    public static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }
    
    public static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                                 + Character.digit(hex.charAt(i+1), 16));
        }
        return data;
    }
}
