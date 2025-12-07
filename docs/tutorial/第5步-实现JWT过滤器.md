# 第5步：实现 JWT 过滤器

## 学习目标
- 理解 Spring Security 过滤器链
- 实现 JWT 认证过滤器
- 保护需要认证的接口

---

## 1. 什么是过滤器？

过滤器就像门卫，每个请求进来都要经过检查：

```
请求 → [过滤器1] → [过滤器2] → [过滤器3] → 控制器
                                              ↓
响应 ← [过滤器1] ← [过滤器2] ← [过滤器3] ← 控制器
```

我们的 JWT 过滤器要做的事：
1. 检查请求头中是否有 Token
2. 如果有，验证 Token 是否有效
3. 如果有效，告诉 Spring Security "这个用户已认证"

---

## 2. 创建 JWT 过滤器

**filter/JwtAuthenticationFilter.java**

```java
package com.example.jwt.filter;

import com.example.jwt.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // 1. 从请求头获取 Authorization
        String authHeader = request.getHeader("Authorization");
        
        System.out.println("=== JWT 过滤器 ===");
        System.out.println("请求路径: " + request.getRequestURI());
        System.out.println("Authorization 头: " + authHeader);

        // 2. 检查是否是 Bearer Token
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            
            // 3. 提取 Token（去掉 "Bearer " 前缀）
            String token = authHeader.substring(7);
            System.out.println("提取的 Token: " + token.substring(0, Math.min(20, token.length())) + "...");

            try {
                // 4. 从 Token 中获取用户名
                String username = jwtUtil.getUsernameFromToken(token);
                System.out.println("Token 中的用户名: " + username);

                // 5. 检查 Token 是否过期
                if (!jwtUtil.isTokenExpired(token)) {
                    
                    // 6. 创建认证对象
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    username,           // 用户名
                                    null,               // 密码（不需要）
                                    new ArrayList<>()   // 权限列表
                            );
                    
                    // 7. 设置请求详情
                    authentication.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );

                    // 8. 将认证信息存入 SecurityContext
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    
                    System.out.println("✓ 认证成功！用户: " + username);
                } else {
                    System.out.println("✗ Token 已过期");
                }
                
            } catch (Exception e) {
                System.out.println("✗ Token 验证失败: " + e.getMessage());
            }
        } else {
            System.out.println("没有找到 Bearer Token");
        }

        // 9. 继续执行后续过滤器
        filterChain.doFilter(request, response);
    }
}
```

---

## 3. 代码详解

### 3.1 关键步骤

| 步骤 | 代码 | 说明 |
|-----|------|------|
| 1 | `request.getHeader("Authorization")` | 获取请求头 |
| 2 | `authHeader.startsWith("Bearer ")` | 检查格式 |
| 3 | `authHeader.substring(7)` | 去掉 "Bearer " 前缀 |
| 4 | `jwtUtil.getUsernameFromToken(token)` | 解析 Token |
| 5 | `jwtUtil.isTokenExpired(token)` | 检查过期 |
| 6-8 | `SecurityContextHolder.getContext().setAuthentication()` | 设置认证状态 |
| 9 | `filterChain.doFilter()` | 继续执行 |

### 3.2 请求头格式

```
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJ1c2VybmFtZSI6...
              ↑      ↑
              |      └── Token 内容
              └── 固定前缀
```

---

## 4. 更新 Security 配置

将过滤器添加到 Spring Security 过滤器链中：

**config/SecurityConfig.java**

```java
package com.example.jwt.config;

import com.example.jwt.filter.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // 禁用 CSRF
            .csrf(csrf -> csrf.disable())
            
            // 配置请求权限
            .authorizeHttpRequests(auth -> auth
                // 公开接口 - 不需要认证
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/test/**").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                
                // 受保护接口 - 需要认证
                .requestMatchers("/api/user/**").authenticated()
                .requestMatchers("/api/admin/**").authenticated()
                
                // 其他接口 - 需要认证
                .anyRequest().authenticated()
            )
            
            // 不使用 Session
            .sessionManagement(session -> 
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            
            // 添加 JWT 过滤器（在 UsernamePasswordAuthenticationFilter 之前）
            .addFilterBefore(
                jwtAuthenticationFilter, 
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
```

---

## 5. 创建受保护的接口

**controller/UserController.java**

```java
package com.example.jwt.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {

    /**
     * 获取当前用户信息
     * 需要携带有效的 JWT Token
     */
    @GetMapping("/me")
    public Map<String, Object> getCurrentUser() {
        // 从 SecurityContext 获取当前认证信息
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        
        Map<String, Object> result = new HashMap<>();
        result.put("username", auth.getName());
        result.put("message", "你已成功访问受保护的接口！");
        result.put("authenticated", auth.isAuthenticated());
        
        return result;
    }

    /**
     * 获取用户资料
     */
    @GetMapping("/profile")
    public Map<String, Object> getProfile() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        
        Map<String, Object> result = new HashMap<>();
        result.put("username", auth.getName());
        result.put("email", auth.getName() + "@example.com");
        result.put("role", "USER");
        result.put("createdAt", "2024-01-01");
        
        return result;
    }
}
```

---

## 6. 测试过滤器

### 6.1 启动项目

```bash
mvn spring-boot:run
```

### 6.2 测试：不带 Token 访问受保护接口

```bash
curl http://localhost:8080/api/user/me
```

返回结果（403 Forbidden）：
```json
{
  "timestamp": "2024-01-01T12:00:00.000+00:00",
  "status": 403,
  "error": "Forbidden",
  "path": "/api/user/me"
}
```

控制台输出：
```
=== JWT 过滤器 ===
请求路径: /api/user/me
Authorization 头: null
没有找到 Bearer Token
```

### 6.3 测试：先登录获取 Token

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "admin", "password": "admin123"}'
```

返回结果：
```json
{
  "success": true,
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJ1c2VybmFtZSI6ImFkbWluIiwic3ViIjoiYWRtaW4iLCJpYXQiOjE3MDE4NTYwMDAsImV4cCI6MTcwMTg1OTYwMH0.xxx",
  "username": "admin"
}
```

### 6.4 测试：带 Token 访问受保护接口

```bash
curl http://localhost:8080/api/user/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJ1c2VybmFtZSI6ImFkbWluIiwic3ViIjoiYWRtaW4iLCJpYXQiOjE3MDE4NTYwMDAsImV4cCI6MTcwMTg1OTYwMH0.xxx"
```

返回结果：
```json
{
  "username": "admin",
  "message": "你已成功访问受保护的接口！",
  "authenticated": true
}
```

控制台输出：
```
=== JWT 过滤器 ===
请求路径: /api/user/me
Authorization 头: Bearer eyJhbGciOiJIUzI1NiJ9...
提取的 Token: eyJhbGciOiJIUzI1Ni...
Token 中的用户名: admin
✓ 认证成功！用户: admin
```

---

## 7. 完整测试流程

```bash
# 步骤 1: 登录获取 Token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "admin", "password": "admin123"}' | jq -r '.token')

echo "获取到的 Token: $TOKEN"

# 步骤 2: 使用 Token 访问受保护接口
curl http://localhost:8080/api/user/me \
  -H "Authorization: Bearer $TOKEN"

# 步骤 3: 访问用户资料
curl http://localhost:8080/api/user/profile \
  -H "Authorization: Bearer $TOKEN"
```

---

## 8. 过滤器执行流程图

```
┌─────────────────────────────────────────────────────────────┐
│                        请求进入                              │
│  GET /api/user/me                                           │
│  Header: Authorization: Bearer eyJ...                       │
└─────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                  JwtAuthenticationFilter                     │
│  1. 提取 Authorization 头                                    │
│  2. 检查是否以 "Bearer " 开头                                │
│  3. 提取 Token                                               │
│  4. 解析 Token，获取用户名                                   │
│  5. 验证 Token 是否过期                                      │
│  6. 创建 Authentication 对象                                 │
│  7. 存入 SecurityContextHolder                              │
└─────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                   其他 Security 过滤器                       │
│  检查 SecurityContext 中是否有认证信息                       │
│  有 → 放行                                                   │
│  无 → 返回 403                                               │
└─────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                     UserController                           │
│  处理请求，返回用户信息                                      │
└─────────────────────────────────────────────────────────────┘
```

---

## 9. 常见问题

### 问题1：Token 格式错误

```
Authorization: eyJhbGciOiJIUzI1NiJ9...  ← 缺少 "Bearer " 前缀
```

**解决**：确保格式为 `Bearer <token>`，注意 Bearer 后有一个空格

### 问题2：Token 过期

控制台显示：`✗ Token 已过期`

**解决**：重新登录获取新 Token

### 问题3：403 Forbidden

**可能原因**：
1. 没有携带 Token
2. Token 无效或过期
3. 接口路径配置错误

---

## 10. 小测验

1. `OncePerRequestFilter` 是什么意思？
2. 为什么要把 JWT 过滤器放在 `UsernamePasswordAuthenticationFilter` 之前？
3. `SecurityContextHolder` 的作用是什么？

<details>
<summary>查看答案</summary>

1. 确保每个请求只经过这个过滤器一次（避免重复执行）
2. 因为我们要在 Spring Security 的默认认证之前完成 JWT 认证
3. 存储当前请求的认证信息，让后续代码可以获取当前用户

</details>

---

## 下一步

👉 [第6步：完善错误处理](第6步-完善错误处理.md)

在下一步，我们将添加更友好的错误处理，比如 Token 过期、无效等情况的处理。
