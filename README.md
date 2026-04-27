# MySQL Demo with Testcontainers

这是一个基于Spring Boot 3的MySQL演示项目，使用Testcontainers实现开发环境的自动化数据库管理。

## 功能变更说明

### 1. 数据库替换
- **原方案**: 使用SQLite嵌入式数据库
- **新方案**: 使用MySQL 8数据库，支持Testcontainers自动启动

### 2. Testcontainers集成
- 本地开发时，自动启动Docker中的MySQL容器
- 测试/生产环境可直接连接外部MySQL服务
- 完全配置化，可通过配置文件开关Testcontainers

## 技术栈
- **Spring Boot**: 3.2.5
- **Java**: 21
- **MySQL**: 8.0
- **Testcontainers**: 1.19.7
- **Maven**: 构建工具

## 配置说明

### application.properties配置项

#### Testcontainers配置
```properties
# Testcontainers开关（true=启用，false=禁用）
testcontainers.enabled=true

# MySQL镜像版本
testcontainers.mysql.image=mysql:8.0

# 数据库名称
testcontainers.mysql.database=testdb

# 用户名
testcontainers.mysql.username=testuser

# 密码
testcontainers.mysql.password=testpass
```

#### 直接连接MySQL配置（当testcontainers.enabled=false时使用）
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/testdb?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
spring.datasource.username=testuser
spring.datasource.password=testpass
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
```

## 环境要求

### 本地开发环境（使用Testcontainers）
1. **Docker**: 必须安装并运行Docker
   - macOS: Docker Desktop
   - Windows: Docker Desktop
   - Linux: Docker Engine
2. **Java**: JDK 21+
3. **Maven**: 3.8+

### 测试/生产环境（不使用Testcontainers）
1. **MySQL Server**: 8.0+ 版本
2. **Java**: JDK 21+
3. **Maven**: 3.8+

## 使用方法

### 本地开发（使用Testcontainers）

1. 确保Docker正在运行
2. 检查`application.properties`中`testcontainers.enabled=true`
3. 运行应用：
   ```bash
   cd main
   mvn spring-boot:run
   ```

### 测试/生产环境（不使用Testcontainers）

1. 准备好MySQL 8.0+ 服务
2. 创建数据库（如`testdb`）
3. 修改`application.properties`：
   ```properties
   testcontainers.enabled=false
   spring.datasource.url=jdbc:mysql://<mysql-host>:<port>/<database>?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
   spring.datasource.username=<your-username>
   spring.datasource.password=<your-password>
   ```
4. 运行应用：
   ```bash
   cd main
   mvn spring-boot:run
   ```

## 代码变更详解

### 1. pom.xml变更

#### 依赖变更
- **移除**: SQLite JDBC驱动
- **添加**: MySQL驱动和Testcontainers依赖

```xml
<!-- 新增依赖管理 -->
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>testcontainers-bom</artifactId>
            <version>${testcontainers.version}</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<!-- 新增依赖 -->
<dependencies>
    <!-- MySQL驱动 -->
    <dependency>
        <groupId>com.mysql</groupId>
        <artifactId>mysql-connector-j</artifactId>
        <scope>runtime</scope>
    </dependency>
    
    <!-- Testcontainers MySQL模块 -->
    <dependency>
        <groupId>org.testcontainers</groupId>
        <artifactId>mysql</artifactId>
        <scope>runtime</scope>
    </dependency>
    
    <!-- Testcontainers JUnit集成 -->
    <dependency>
        <groupId>org.testcontainers</groupId>
        <artifactId>junit-jupiter</artifactId>
        <scope>test</scope>
    </dependency>
</dependencies>
```

### 2. schema.sql变更

#### 语法转换
从SQLite语法转换为MySQL语法：

| SQLite语法 | MySQL语法 | 说明 |
|-----------|----------|------|
| `INTEGER PRIMARY KEY AUTOINCREMENT` | `INT AUTO_INCREMENT PRIMARY KEY` | 主键自增 |
| `TEXT` | `VARCHAR(n)` 或 `TEXT` | 文本类型 |
| `REAL` | `DECIMAL(5,2)` | 小数类型 |
| `TEXT` (日期) | `DATE` | 日期类型 |

#### 变更示例
```sql
-- SQLite版本
CREATE TABLE IF NOT EXISTS student (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    age INTEGER,
    gender TEXT,
    email TEXT
);

-- MySQL版本
CREATE TABLE IF NOT EXISTS student (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    age INT,
    gender VARCHAR(10),
    email VARCHAR(100)
);
```

### 3. application.properties变更

#### 主要变更
1. 更新应用名称
2. 添加Testcontainers配置项
3. 添加MySQL连接配置
4. 添加连接池配置
5. 添加Testcontainers日志级别

```properties
# Testcontainers配置
testcontainers.enabled=true
testcontainers.mysql.image=mysql:8.0
testcontainers.mysql.database=testdb
testcontainers.mysql.username=testuser
testcontainers.mysql.password=testpass

# MySQL数据库配置（当testcontainers.enabled=false时使用）
spring.datasource.url=jdbc:mysql://localhost:3306/testdb?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
spring.datasource.username=testuser
spring.datasource.password=testpass
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

# 连接池配置
spring.datasource.hikari.maximum-pool-size=10
spring.datasource.hikari.minimum-idle=5
spring.datasource.hikari.idle-timeout=30000
spring.datasource.hikari.connection-timeout=30000
```

### 4. 新增TestcontainersConfig配置类

#### 核心功能
1. **条件化启用**: 使用`@ConditionalOnProperty`根据配置决定是否启用
2. **容器管理**: 自动启动和停止MySQL容器
3. **动态数据源**: 自动创建使用容器连接的DataSource
4. **生命周期管理**: 应用关闭时自动停止容器

#### 关键代码
```java
@Configuration
@ConditionalOnProperty(name = "testcontainers.enabled", havingValue = "true")
public class TestcontainersConfig {

    // 启动MySQL容器
    @Bean
    public MySQLContainer<?> mysqlContainer() {
        MySQLContainer<?> mysqlContainer = new MySQLContainer<>(
            DockerImageName.parse(mysqlImage))
            .withDatabaseName(database)
            .withUsername(username)
            .withPassword(password)
            .withEnv("MYSQL_ROOT_PASSWORD", password)
            .withCommand("--default-authentication-plugin=mysql_native_password")
            .withReuse(false);

        mysqlContainer.start();
        return mysqlContainer;
    }

    // 创建使用容器的DataSource
    @Bean
    @Primary
    public DataSource dataSource(MySQLContainer<?> mysqlContainer) {
        return DataSourceBuilder.create()
                .url(mysqlContainer.getJdbcUrl())
                .username(mysqlContainer.getUsername())
                .password(mysqlContainer.getPassword())
                .driverClassName(mysqlContainer.getDriverClassName())
                .build();
    }

    // 应用关闭时停止容器
    @PreDestroy
    public void stopContainer() {
        if (mysqlContainer != null && mysqlContainer.isRunning()) {
            mysqlContainer.stop();
        }
    }
}
```

## API接口

应用启动后，可访问以下接口：

### 学生管理
- `GET /api/students` - 获取所有学生
- `GET /api/students/{id}` - 根据ID获取学生
- `POST /api/students` - 创建学生
- `PUT /api/students/{id}` - 更新学生
- `DELETE /api/students/{id}` - 删除学生

### 成绩管理
- `GET /api/scores` - 获取所有成绩
- `GET /api/scores/{id}` - 根据ID获取成绩
- `GET /api/scores/student/{studentId}` - 获取学生的所有成绩
- `POST /api/scores` - 创建成绩
- `PUT /api/scores/{id}` - 更新成绩
- `DELETE /api/scores/{id}` - 删除成绩

## 测试示例

### 获取所有学生
```bash
curl http://localhost:8080/api/students
```

### 创建学生
```bash
curl -X POST http://localhost:8080/api/students \
  -H "Content-Type: application/json" \
  -d '{"name":"赵六","age":22,"gender":"男","email":"zhaoliu@example.com"}'
```

## 常见问题

### 1. Testcontainers无法启动
- **问题**: 应用启动时提示无法连接Docker
- **解决方案**: 确保Docker正在运行，并且当前用户有权限访问Docker

### 2. 端口冲突
- **问题**: MySQL容器端口被占用
- **解决方案**: Testcontainers会自动映射随机端口，无需担心端口冲突

### 3. 数据库初始化失败
- **问题**: schema.sql执行失败
- **解决方案**: 检查SQL语法是否符合MySQL 8.0规范，确保没有使用SQLite特有的语法

### 4. 生产环境配置
- **问题**: 如何在生产环境禁用Testcontainers
- **解决方案**: 设置`testcontainers.enabled=false`，并配置正确的MySQL连接信息

## 注意事项

1. **Docker依赖**: 使用Testcontainers时必须确保Docker正在运行
2. **资源占用**: Testcontainers会启动Docker容器，注意系统资源占用
3. **数据持久化**: Testcontainers默认不持久化数据，重启应用后数据会丢失
4. **网络配置**: 确保Docker网络配置正确，容器可以正常访问

## 后续优化建议

1. **添加测试**: 使用Testcontainers编写集成测试
2. **环境隔离**: 使用Spring Profiles区分不同环境
3. **配置加密**: 对数据库密码等敏感信息进行加密
4. **监控集成**: 添加数据库连接池监控和健康检查
