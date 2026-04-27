package com.example.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import jakarta.annotation.PreDestroy;
import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Configuration
@ConditionalOnProperty(name = "testcontainers.enabled", havingValue = "true")
public class TestcontainersConfig {

    private static final Logger logger = LoggerFactory.getLogger(TestcontainersConfig.class);
    
    private static final String CONTAINER_NAME = "mysql-demo-container";
    private static final int MYSQL_DEFAULT_PORT = 3306;
    private static final int MAX_WAIT_SECONDS = 120;
    private static final int CHECK_INTERVAL_SECONDS = 3;

    @Value("${testcontainers.mysql.image:mysql:8.0}")
    private String mysqlImage;

    @Value("${testcontainers.mysql.database:testdb}")
    private String database;

    @Value("${testcontainers.mysql.username:testuser}")
    private String username;

    @Value("${testcontainers.mysql.password:testpass}")
    private String password;

    private String containerId;
    private Integer mappedPort;

    @Bean
    public String mysqlContainerInfo() {
        logger.info("Starting MySQL container using Docker CLI...");
        logger.info("MySQL Image: {}", mysqlImage);
        logger.info("Database: {}", database);
        logger.info("Username: {}", username);

        try {
            if (isContainerRunning()) {
                logger.info("Container {} is already running, reusing it...", CONTAINER_NAME);
                this.mappedPort = getMappedPort();
                logger.info("Reusing container with mapped port: {}", mappedPort);
            } else {
                stopAndRemoveExistingContainer();
                createAndStartContainer();
                waitForMySQLReady();
            }

            String jdbcUrl = String.format(
                "jdbc:mysql://localhost:%d/%s?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true",
                mappedPort, database
            );

            logger.info("==============================================");
            logger.info("MySQL container started successfully!");
            logger.info("Container ID: {}", containerId);
            logger.info("Container Name: {}", CONTAINER_NAME);
            logger.info("JDBC URL: {}", jdbcUrl);
            logger.info("Username: {}", username);
            logger.info("Mapped Port: {}", mappedPort);
            logger.info("==============================================");

            return containerId;

        } catch (Exception e) {
            logger.error("Failed to start MySQL container", e);
            throw new RuntimeException("Failed to start MySQL container: " + e.getMessage(), e);
        }
    }

    @Bean
    @Primary
    public DataSource dataSource(String containerInfo) {
        logger.info("Creating datasource for MySQL container...");

        String jdbcUrl = String.format(
            "jdbc:mysql://localhost:%d/%s?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true",
            mappedPort, database
        );

        return DataSourceBuilder.create()
                .url(jdbcUrl)
                .username(username)
                .password(password)
                .driverClassName("com.mysql.cj.jdbc.Driver")
                .build();
    }

    @PreDestroy
    public void stopContainer() {
        logger.info("Stopping and cleaning up MySQL container...");
        
        if (containerId != null) {
            try {
                executeDockerCommand("stop", CONTAINER_NAME);
                logger.info("Container stopped successfully");
                
                executeDockerCommand("rm", CONTAINER_NAME);
                logger.info("Container removed successfully");
                
            } catch (Exception e) {
                logger.warn("Failed to stop/remove container: {}", e.getMessage());
            }
        }
    }

    private boolean isContainerRunning() throws Exception {
        logger.debug("Checking if container {} is running...", CONTAINER_NAME);
        
        Process process = executeDockerCommand(
            "ps", "--filter", "name=" + CONTAINER_NAME, "--format", "{{.Names}}"
        );
        
        String output = readProcessOutput(process);
        boolean isRunning = output != null && output.contains(CONTAINER_NAME);
        
        logger.debug("Container {} running status: {}", CONTAINER_NAME, isRunning);
        return isRunning;
    }

    private void stopAndRemoveExistingContainer() throws Exception {
        logger.debug("Checking for existing container {}...", CONTAINER_NAME);
        
        Process process = executeDockerCommand(
            "ps", "-a", "--filter", "name=" + CONTAINER_NAME, "--format", "{{.Names}}"
        );
        
        String output = readProcessOutput(process);
        if (output != null && output.contains(CONTAINER_NAME)) {
            logger.info("Found existing container, stopping and removing...");
            executeDockerCommand("stop", CONTAINER_NAME);
            executeDockerCommand("rm", CONTAINER_NAME);
            logger.info("Existing container removed");
        }
    }

    private void createAndStartContainer() throws Exception {
        logger.info("Creating and starting MySQL container...");
        logger.info("Using image: {}", mysqlImage);
        
        String[] command = {
            "docker", "run", "-d",
            "--name", CONTAINER_NAME,
            "-e", "MYSQL_ROOT_PASSWORD=" + password,
            "-e", "MYSQL_DATABASE=" + database,
            "-e", "MYSQL_USER=" + username,
            "-e", "MYSQL_PASSWORD=" + password,
            "-p", "0:" + MYSQL_DEFAULT_PORT,
            mysqlImage,
            "--default-authentication-plugin=mysql_native_password"
        };

        logger.info("Executing docker run command...");
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        
        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        String output = readProcessOutput(process);
        
        if (!finished) {
            logger.error("Docker run command timed out after 30 seconds");
            process.destroyForcibly();
            throw new RuntimeException("Docker run command timed out after 30 seconds");
        }
        
        int exitCode = process.exitValue();
        
        if (exitCode != 0) {
            logger.error("Docker run failed with exit code: {}", exitCode);
            logger.error("Output: {}", output);
            throw new RuntimeException("Failed to start MySQL container. Exit code: " + exitCode + ", Output: " + output);
        }

        this.containerId = output.trim();
        logger.info("Container created with ID: {}", containerId);
        
        Thread.sleep(2000);
        
        this.mappedPort = getMappedPort();
        logger.info("Container mapped port: {}", mappedPort);
    }

    private Integer getMappedPort() throws Exception {
        logger.debug("Getting mapped port for container {}...", CONTAINER_NAME);
        
        Process process = executeDockerCommand(
            "port", CONTAINER_NAME, String.valueOf(MYSQL_DEFAULT_PORT)
        );
        
        String output = readProcessOutput(process);
        logger.debug("Docker port output: {}", output);
        
        if (output == null || output.isEmpty()) {
            throw new RuntimeException("Could not get mapped port for container. Output: " + output);
        }

        Pattern pattern = Pattern.compile(":(\\d+)");
        Matcher matcher = pattern.matcher(output);
        
        if (matcher.find()) {
            String portStr = matcher.group(1);
            Integer port = Integer.parseInt(portStr);
            logger.debug("Extracted mapped port: {}", port);
            return port;
        }

        throw new RuntimeException("Could not parse mapped port from: " + output);
    }

    private void waitForMySQLReady() throws Exception {
        logger.info("Waiting for MySQL to be ready...");
        logger.info("This may take up to {} seconds", MAX_WAIT_SECONDS);
        
        int waitedSeconds = 0;
        
        while (waitedSeconds < MAX_WAIT_SECONDS) {
            try {
                logger.debug("Checking MySQL readiness (attempt {} of {})...", 
                    (waitedSeconds / CHECK_INTERVAL_SECONDS) + 1, 
                    MAX_WAIT_SECONDS / CHECK_INTERVAL_SECONDS);
                
                if (isMySQLReady()) {
                    logger.info("MySQL is ready after {} seconds!", waitedSeconds);
                    return;
                }
                
                logger.debug("MySQL not ready yet, waiting {} seconds...", CHECK_INTERVAL_SECONDS);
                Thread.sleep(CHECK_INTERVAL_SECONDS * 1000L);
                waitedSeconds += CHECK_INTERVAL_SECONDS;
                
            } catch (Exception e) {
                logger.debug("MySQL not ready yet: {}", e.getMessage());
                Thread.sleep(CHECK_INTERVAL_SECONDS * 1000L);
                waitedSeconds += CHECK_INTERVAL_SECONDS;
            }
        }

        logger.error("MySQL did not become ready within {} seconds", MAX_WAIT_SECONDS);
        
        try {
            Process logsProcess = executeDockerCommand("logs", CONTAINER_NAME);
            String logs = readProcessOutput(logsProcess);
            logger.error("Container logs:\n{}", logs);
        } catch (Exception e) {
            logger.error("Could not get container logs: {}", e.getMessage());
        }
        
        throw new RuntimeException("MySQL did not become ready within " + MAX_WAIT_SECONDS + " seconds");
    }

    private boolean isMySQLReady() throws Exception {
        String[] command = {
            "docker", "exec", CONTAINER_NAME,
            "mysqladmin",
            "-u", username,
            "-p" + password,
            "ping",
            "-h", "localhost"
        };

        logger.debug("Executing mysqladmin ping...");
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        
        boolean finished = process.waitFor(10, TimeUnit.SECONDS);
        
        if (!finished) {
            logger.debug("mysqladmin ping timed out");
            process.destroyForcibly();
            return false;
        }

        int exitCode = process.exitValue();
        String output = readProcessOutput(process);
        
        logger.debug("mysqladmin ping exit code: {}, output: {}", exitCode, output);
        
        return exitCode == 0 && output != null && output.contains("mysqld is alive");
    }

    private Process executeDockerCommand(String... args) throws Exception {
        String[] command = new String[args.length + 1];
        command[0] = "docker";
        System.arraycopy(args, 0, command, 1, args.length);
        
        logger.debug("Executing docker command: {}", String.join(" ", command));
        
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        return pb.start();
    }

    private String readProcessOutput(Process process) throws Exception {
        StringBuilder output = new StringBuilder();
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }
        
        return output.toString().trim();
    }
}
