package com.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.File;

@SpringBootApplication
public class SqliteDemoApplication {

    private static final Logger logger = LoggerFactory.getLogger(SqliteDemoApplication.class);

    private static final String[] DOCKER_SOCKET_PATHS = {
        "/var/run/docker.sock",
        System.getProperty("user.home") + "/.docker/run/docker.sock",
        System.getProperty("user.home") + "/Library/Containers/com.docker.docker/Data/docker.sock",
        System.getProperty("user.home") + "/Library/Containers/com.docker.docker/Data/vms/0/tty"
    };

    public static void main(String[] args) {
        initializeDockerEnvironment();
        
        SpringApplication.run(SqliteDemoApplication.class, args);
        
        System.out.println("==============================================");
        System.out.println("  Spring Boot 3 + MySQL Demo 启动成功!");
        System.out.println("==============================================");
        System.out.println("API 端点:");
        System.out.println("  学生管理: http://localhost:8080/api/students");
        System.out.println("  成绩管理: http://localhost:8080/api/scores");
        System.out.println("==============================================");
    }

    private static void initializeDockerEnvironment() {
        // 禁用Testcontainers的Ryuk资源清理容器
        // Ryuk需要从Docker Hub拉取镜像，在网络受限环境中可能失败
        System.setProperty("testcontainers.ryuk.disabled", "true");
        System.setProperty("TESTCONTAINERS_RYUK_DISABLED", "true");
        
        logger.info("Initializing Docker environment before Spring Boot startup...");
        logger.info("Ryuk container is disabled to avoid Docker Hub image pull issues");
        
        String dockerHost = System.getenv("DOCKER_HOST");
        String socketOverride = System.getenv("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE");
        
        logger.info("Environment DOCKER_HOST: {}", dockerHost);
        logger.info("Environment TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE: {}", socketOverride);
        logger.info("System property DOCKER_HOST: {}", System.getProperty("DOCKER_HOST"));
        logger.info("System property TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE: {}", System.getProperty("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE"));
        logger.info("System property testcontainers.ryuk.disabled: {}", System.getProperty("testcontainers.ryuk.disabled"));
        
        if (dockerHost == null || dockerHost.isEmpty()) {
            for (String socketPath : DOCKER_SOCKET_PATHS) {
                File socketFile = new File(socketPath);
                if (socketFile.exists()) {
                    logger.info("Found Docker socket at: {}", socketPath);
                    
                    String unixSocketUrl = "unix://" + socketPath;
                    System.setProperty("DOCKER_HOST", unixSocketUrl);
                    System.setProperty("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE", socketPath);
                    
                    logger.info("Set system property DOCKER_HOST to: {}", unixSocketUrl);
                    logger.info("Set system property TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE to: {}", socketPath);
                    return;
                } else {
                    logger.debug("Docker socket not found at: {}", socketPath);
                }
            }
            
            logger.warn("==============================================");
            logger.warn("WARNING: Could not find Docker socket!");
            logger.warn("==============================================");
            logger.warn("Expected locations:");
            for (String path : DOCKER_SOCKET_PATHS) {
                logger.warn("  - {}", path);
            }
            logger.warn("==============================================");
            logger.warn("Solution:");
            logger.warn("1. Make sure Docker Desktop is running");
            logger.warn("2. Create a symlink: sudo ln -sf ~/.docker/run/docker.sock /var/run/docker.sock");
            logger.warn("3. Or set environment variables:");
            logger.warn("   export DOCKER_HOST=unix:///Users/yiigaa/.docker/run/docker.sock");
            logger.warn("   export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/Users/yiigaa/.docker/run/docker.sock");
            logger.warn("==============================================");
        } else {
            logger.info("DOCKER_HOST is already set to: {}", dockerHost);
        }
    }
}
