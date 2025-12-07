# 第2步：创建 Spring Boot 项目

## 学习目标
- 创建一个 Spring Boot 项目
- 添加必要的依赖
- 理解项目结构

---

## 1. 创建项目

### 方式一：使用 Spring Initializr（推荐）

1. 打开 https://start.spring.io
2. 填写配置：
   - **Project**: Maven
   - **Language**: Java
   - **Spring Boot**: 3.2.x（最新稳定版）
   - **Group**: com.example
   - **Artifact**: jwt-demo
   - **Packaging**: Jar
   - **Java**: 17

3. 添加依赖（点击 "Add Dependencies"）：
   - Spring Web
   - Spring Security
   - Lombok（可选，简化代码）

4. 点击 "Generate" 下载项目

### 方式二：手动创建 pom.xml

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.2.0</version>
    </parent>
    
    <groupId>com.example</groupId>
    <artifactId>jwt-demo</artifactId>
    <version>1.0.0</version>
    <name>jwt-demo</name>
    <description>JWT Spring Boot Demo</description>
    
    <properties>
        <java.version>17</java.version>
    </properties>
    
    <dependencies>
        <!-- Spring Boot Web -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        
        <!-- Spring Security -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        
        <!-- JWT 库 (JJWT) -->
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-api</artifactId>
            <version>0.11.5</version>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-impl</artifactId>
            <version>0.11.5</version>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-jackson</artifactId>
            <version>0.11.5</version>
            <scope>runtime</scope>
        </dependency>
        
        <!-- Lombok（可选） -->
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        
        <!-- 测试 -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
    
    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

---

## 2. 项目结构

创建以下目录结构：

```
src/main/java/com/example/jwt/
├── JwtDemoApplication.java      # 启动类
├── config/                       # 配置类
│   └── SecurityConfig.java
├── controller/                   # 控制器
│   └── AuthController.java
├── dto/                          # 数据传输对象
│   ├── LoginRequest.java
│   └── LoginResponse.java
├── filter/                       # 过滤器
│   └── JwtFilter.java
├── service/                      # 服务层
│   └── UserService.java
└── util/                         # 工具类
    └── JwtUtil.java

src/main/resources/
└── application.properties        # 配置文件
```

---

## 3. 创建启动类

**JwtDemoApplication.java**
```java
package com.example.jwt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class JwtDemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(JwtDemoApplication.class, args);
    }
}
```

---

## 4. 配置文件

**application.properties**
```properties
# 应用名称
spring.application.name=jwt-demo

# 服务端口
server.port=8080

# JWT 密钥（生产环境请使用更复杂的密钥）
jwt.secret=mySecretKey12345678901234567890123456789012345678901234567890
# JWT 过期时间（毫秒）：1小时 = 3600000
jwt.expiration=3600000
```

> ⚠️ **注意**：密钥长度至少 64 字符（对于 HS256 算法）

---

## 5. 验证项目能启动

### 5.1 临时禁用 Security（方便测试）

创建一个临时的 Security 配置：

**config/SecurityConfig.java**
```java
package com.example.jwt.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // 暂时允许所有请求（后面会修改）
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            )
            // 暂时禁用 CSRF
            .csrf(csrf -> csrf.disable());
        
        return http.build();
    }
}
```

### 5.2 创建测试接口

**controller/HelloController.java**
```java
package com.example.jwt.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "Hello, JWT!";
    }
}
```

### 5.3 启动并测试

```bash
# 启动项目
mvn spring-boot:run

# 或者在 IDE 中运行 JwtDemoApplication
```

打开浏览器访问：http://localhost:8080/hello

如果看到 `Hello, JWT!`，说明项目创建成功！

---

## 6. 小测验

1. JJWT 库需要添加几个依赖？分别是什么？
2. `application.properties` 中的 `jwt.secret` 有什么用？
3. 为什么要临时禁用 Spring Security？

<details>
<summary>查看答案</summary>

1. 3个依赖：`jjwt-api`（API接口）、`jjwt-impl`（实现）、`jjwt-jackson`（JSON处理）
2. 用于签名和验证 JWT，必须保密
3. 因为 Spring Security 默认会拦截所有请求要求登录，我们还没实现 JWT 认证

</details>

---

## 下一步

👉 [第3步：实现JWT工具类](第3步-实现JWT工具类.md)

在下一步，我们将实现生成和验证 JWT 的核心代码。
