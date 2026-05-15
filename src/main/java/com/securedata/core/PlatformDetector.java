package com.securedata.core;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

public class PlatformDetector {
    private static final Logger logger = LoggerFactory.getLogger(PlatformDetector.class);
    
    public PlatformInfo detect() {
        String osName = System.getProperty("os.name").toLowerCase();
        String osArch = System.getProperty("os.arch").toLowerCase();
        String osVersion = System.getProperty("os.version");
        
        logger.info("检测操作系统: name=" + osName + ", arch=" + osArch + ", version=" + osVersion);
        
        PlatformType type = determinePlatformType(osName);
        PlatformArch arch = determineArchitecture(osArch);
        
        String resourcePath = resolveResourcePath(type, arch);
        
        PlatformInfo info = new PlatformInfo(type, arch, osVersion, resourcePath);
        logger.info("平台检测结果: " + info);
        
        return info;
    }
    
    private PlatformType determinePlatformType(String osName) {
        if (osName.contains("windows")) {
            if (osName.contains("7") || osName.contains("8")) {
                return PlatformType.WINDOWS_32;
            }
            return PlatformType.WINDOWS_64;
        }
        
        if (osName.contains("linux") || osName.contains("kylin") || osName.contains("麒麟")) {
            return PlatformType.LINUX_KYLIN;
        }
        
        if (osName.contains("mac") || osName.contains("darwin")) {
            return PlatformType.MACOS;
        }
        
        logger.warn("未识别的操作系统，默认为Windows 64位");
        return PlatformType.WINDOWS_64;
    }
    
    private PlatformArch determineArchitecture(String osArch) {
        if (osArch.contains("x86") || osArch.contains("i386") || 
            osArch.contains("i486") || osArch.contains("i586") || 
            osArch.contains("i686") || osArch.contains("32")) {
            return PlatformArch.X86_32;
        }
        
        if (osArch.contains("amd64") || osArch.contains("x86_64") || 
            osArch.contains("x64") || osArch.contains("64")) {
            return PlatformArch.X86_64;
        }
        
        if (osArch.contains("arm64") || osArch.contains("aarch64")) {
            return PlatformArch.ARM_64;
        }
        
        if (osArch.contains("arm") || osArch.contains("32")) {
            return PlatformArch.ARM_32;
        }
        
        logger.warn("未识别的架构，默认为x86_64");
        return PlatformArch.X86_64;
    }
    
    private String resolveResourcePath(PlatformType type, PlatformArch arch) {
        StringBuilder path = new StringBuilder();
        path.append("resources");
        path.append(File.separator);
        path.append("duckdb-extensions");
        path.append(File.separator);
        
        switch (type) {
            case WINDOWS_32:
                path.append("win32");
                break;
            case WINDOWS_64:
                path.append("win64");
                break;
            case LINUX_KYLIN:
                path.append("kylin");
                break;
            case MACOS:
                path.append("macos");
                break;
            default:
                path.append("win64");
        }
        
        path.append(File.separator);
        
        if (type == PlatformType.LINUX_KYLIN) {
            path.append("lib");
        }
        
        return path.toString();
    }
    
    public static class PlatformInfo {
        private final PlatformType type;
        private final PlatformArch arch;
        private final String osVersion;
        private final String resourcePath;
        
        public PlatformInfo(PlatformType type, PlatformArch arch, 
                          String osVersion, String resourcePath) {
            this.type = type;
            this.arch = arch;
            this.osVersion = osVersion;
            this.resourcePath = resourcePath;
        }
        
        public PlatformType getType() {
            return type;
        }
        
        public PlatformArch getArch() {
            return arch;
        }
        
        public String getOsVersion() {
            return osVersion;
        }
        
        public String getResourcePath() {
            return resourcePath;
        }
        
        public boolean isWindows() {
            return type == PlatformType.WINDOWS_32 || type == PlatformType.WINDOWS_64;
        }
        
        public boolean isLinux() {
            return type == PlatformType.LINUX_KYLIN;
        }
        
        public boolean isMacOS() {
            return type == PlatformType.MACOS;
        }
        
        public boolean is64Bit() {
            return arch == PlatformArch.X86_64 || arch == PlatformArch.ARM_64;
        }
        
        @Override
        public String toString() {
            return String.format("PlatformInfo[type=%s, arch=%s, version=%s, path=%s]",
                type, arch, osVersion, resourcePath);
        }
    }
    
    public enum PlatformType {
        WINDOWS_32("Windows 7/8 32-bit"),
        WINDOWS_64("Windows 10/11 64-bit"),
        LINUX_KYLIN("Kylin Linux"),
        MACOS("macOS");
        
        private final String description;
        
        PlatformType(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }
    
    public enum PlatformArch {
        X86_32("x86 32-bit"),
        X86_64("x86 64-bit"),
        ARM_32("ARM 32-bit"),
        ARM_64("ARM 64-bit");
        
        private final String description;
        
        PlatformArch(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }
}
