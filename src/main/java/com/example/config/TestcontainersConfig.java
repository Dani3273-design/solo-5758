package com.example.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(name = "testcontainers.enabled", havingValue = "true")
public class TestcontainersConfig {

    private static final Logger logger = LoggerFactory.getLogger(TestcontainersConfig.class);

    @Value("${testcontainers.mysql.image:mysql:8.0}")
    private String mysqlImage;

    @Value("${testcontainers.mysql.database:testdb}")
    private String database;

    @Value("${testcontainers.mysql.username:testuser}")
    private String username;

    @Value("${testcontainers.mysql.password:testpass}")
    private String password;

    private MySQLContainer<?> mysqlContainer;

    @Bean
    public MySQLContainer<?> mysqlContainer() {
        logger.info("Starting MySQL container with image: {}", mysqlImage);
        
        mysqlContainer = new MySQLContainer<>(DockerImageName.parse(mysqlImage))
                .withDatabaseName(database)
                .withUsername(username)
                .withPassword(password)
                .withEnv("MYSQL_ROOT_PASSWORD", password)
                .withCommand("--default-authentication-plugin=mysql_native_password")
                .withReuse(false);

        mysqlContainer.start();
        
        logger.info("MySQL container started successfully.");
        logger.info("JDBC URL: {}", mysqlContainer.getJdbcUrl());
        logger.info("Username: {}", mysqlContainer.getUsername());
        logger.info("Host: {}", mysqlContainer.getHost());
        logger.info("Port: {}", mysqlContainer.getMappedPort(3306));
        
        return mysqlContainer;
    }

    @Bean
    @Primary
    public DataSource dataSource(MySQLContainer<?> mysqlContainer) {
        logger.info("Creating datasource for Testcontainers MySQL...");
        
        return DataSourceBuilder.create()
                .url(mysqlContainer.getJdbcUrl())
                .username(mysqlContainer.getUsername())
                .password(mysqlContainer.getPassword())
                .driverClassName(mysqlContainer.getDriverClassName())
                .build();
    }

    @PreDestroy
    public void stopContainer() {
        if (mysqlContainer != null && mysqlContainer.isRunning()) {
            logger.info("Stopping MySQL container...");
            mysqlContainer.stop();
            logger.info("MySQL container stopped.");
        }
    }
}
