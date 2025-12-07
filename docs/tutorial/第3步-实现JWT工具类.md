# 第3步：实现 JWT 工具类

## 学习目标
- 使用 JJWT 库生成 Token
- 使用 JJWT 库解析和验证 Token
- 理解每一行代码的作用

---

## 1. 创建 JwtUtil 工具类

**util/JwtUtil.java**

```java
package com.example.jwt.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    /**
     * 生成 JWT Token
     * @param username 用户名
     * @return JWT Token 字符串
     */
    public String generateToken(String username) {
        // 1. 创建 claims（载荷数据）
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        
        // 2. 获取当前时间
        Date now = new Date();
        
        // 3. 计算过期时间
        Date expiryDate = new Date(now.getTime() + expiration);
        
        // 4. 构建并返回 JWT
        return Jwts.builder()
                .setClaims(claims)           // 设置载荷
                .setSubject(username)        // 设置主题（用户标识）
                .setIssuedAt(now)            // 设置签发时间
                .setExpiration(expiryDate)   // 设置过期时间
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)  // 签名
                .compact();                  // 生成紧凑格式的 Token
    }

    /**
     * 从 Token 中获取用户名
     */
    public String getUsernameFromToken(String token) {
        Claims claims = parseToken(token);
        return claims.getSubject();
    }

    /**
     * 验证 Token 是否有效
     */
    public boolean validateToken(String token, String username) {
        try {
            String tokenUsername = getUsernameFromToken(token);
            return tokenUsername.equals(username) && !isTokenExpired(token);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查 Token 是否过期
     */
    public boolean isTokenExpired(String token) {
        Date expiration = parseToken(token).getExpiration();
        return expiration.before(new Date());
    }

    /**
     * 解析 Token，获取 Claims
     */
    private Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())  // 设置签名密钥
                .build()
                .parseClaimsJws(token)           // 解析 Token
                .getBody();                      // 获取载荷
    }

    /**
     * 获取签名密钥
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
```

---

## 2. 代码详解

### 2.1 生成 Token 的流程

```
用户名 "zhangsan"
        ↓
   创建 Claims（载荷）
        ↓
   设置签发时间、过期时间
        ↓
   使用密钥签名
        ↓
   生成 Token 字符串
```

### 2.2 关键方法解释

| 方法 | 作用 |
|-----|------|
| `setClaims()` | 设置自定义数据 |
| `setSubject()` | 设置用户标识（通常是用户名或ID） |
| `setIssuedAt()` | 设置签发时间 |
| `setExpiration()` | 设置过期时间 |
| `signWith()` | 使用密钥和算法签名 |
| `compact()` | 生成最终的 Token 字符串 |

### 2.3 解析 Token 的流程

```
Token 字符串
        ↓
   设置签名密钥
        ↓
   解析并验证签名
        ↓
   获取 Claims（载荷）
        ↓
   读取用户信息
```

---

## 3. 测试 JWT 工具类

创建一个测试类来验证我们的代码：

**test/java/com/example/jwt/JwtUtilTest.java**

```java
package com.example.jwt;

import com.example.jwt.util.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class JwtUtilTest {

    @Autowired
    private JwtUtil jwtUtil;

    @Test
    void testGenerateAndValidateToken() {
        // 1. 生成 Token
        String username = "zhangsan";
        String token = jwtUtil.generateToken(username);
        
        System.out.println("生成的 Token: " + token);
        
        // 2. 验证 Token 不为空
        assertNotNull(token);
        
        // 3. 从 Token 中获取用户名
        String extractedUsername = jwtUtil.getUsernameFromToken(token);
        assertEquals(username, extractedUsername);
        
        // 4. 验证 Token 有效
        assertTrue(jwtUtil.validateToken(token, username));
        
        // 5. 验证 Token 未过期
        assertFalse(jwtUtil.isTokenExpired(token));
        
        System.out.println("所有测试通过！");
    }

    @Test
    void testInvalidToken() {
        // 测试无效的 Token
        String fakeToken = "eyJhbGciOiJIUzI1NiJ9.fake.token";
        
        assertThrows(Exception.class, () -> {
            jwtUtil.getUsernameFromToken(fakeToken);
        });
        
        System.out.println("无效 Token 测试通过！");
    }
}
```

运行测试：
```bash
mvn test -Dtest=JwtUtilTest
```

---

## 4. 创建测试接口

为了更直观地看到效果，创建一个测试接口：

**controller/JwtTestController.java**

```java
package com.example.jwt.controller;

import com.example.jwt.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/test")
public class JwtTestController {

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 生成 Token
     * GET /api/test/token?username=zhangsan
     */
    @GetMapping("/token")
    public Map<String, Object> generateToken(@RequestParam String username) {
        String token = jwtUtil.generateToken(username);
        
        Map<String, Object> result = new HashMap<>();
        result.put("username", username);
        result.put("token", token);
        result.put("message", "Token 生成成功！");
        
        return result;
    }

    /**
     * 验证 Token
     * GET /api/test/validate?token=xxx
     */
    @GetMapping("/validate")
    public Map<String, Object> validateToken(@RequestParam String token) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            String username = jwtUtil.getUsernameFromToken(token);
            boolean isExpired = jwtUtil.isTokenExpired(token);
            
            result.put("valid", true);
            result.put("username", username);
            result.put("expired", isExpired);
            result.put("message", "Token 验证成功！");
        } catch (Exception e) {
            result.put("valid", false);
            result.put("message", "Token 无效: " + e.getMessage());
        }
        
        return result;
    }
}
```

---

## 5. 动手实验

### 5.1 启动项目

```bash
mvn spring-boot:run
```

### 5.2 生成 Token

打开浏览器或使用 curl：

```bash
curl "http://localhost:8080/api/test/token?username=zhangsan"
```

返回结果：
```json
{
  "username": "zhangsan",
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJ1c2VybmFtZSI6InpoYW5nc2FuIiwic3ViIjoiemhhbmdzYW4iLCJpYXQiOjE3MDE4NTYwMDAsImV4cCI6MTcwMTg1OTYwMH0.xxx",
  "message": "Token 生成成功！"
}
```

### 5.3 验证 Token

复制上面返回的 token，然后：

```bash
curl "http://localhost:8080/api/test/validate?token=你的token"
```

返回结果：
```json
{
  "valid": true,
  "username": "zhangsan",
  "expired": false,
  "message": "Token 验证成功！"
}
```

### 5.4 测试篡改 Token

修改 token 中的任意字符，再次验证：

```bash
curl "http://localhost:8080/api/test/validate?token=篡改后的token"
```

返回结果：
```json
{
  "valid": false,
  "message": "Token 无效: JWT signature does not match..."
}
```

---

## 6. 常见错误

### 错误1：密钥太短

```
io.jsonwebtoken.security.WeakKeyException: 
The specified key byte array is 32 bits which is not secure enough for any JWT HMAC-SHA algorithm.
```

**解决**：确保 `jwt.secret` 至少 64 字符

### 错误2：Token 格式错误

```
io.jsonwebtoken.MalformedJwtException: JWT strings must contain exactly 2 period characters.
```

**解决**：检查 Token 是否完整，必须有两个 `.`

### 错误3：签名验证失败

```
io.jsonwebtoken.SignatureException: JWT signature does not match locally computed signature.
```

**解决**：Token 被篡改了，或者使用了不同的密钥

---

## 7. 小测验

1. `setSubject()` 和 `setClaims()` 有什么区别？
2. 如果修改了 `jwt.secret`，之前生成的 Token 还能用吗？
3. Token 过期后会发生什么？

<details>
<summary>查看答案</summary>

1. `setSubject()` 设置标准的 `sub` 字段，`setClaims()` 可以设置任意自定义字段
2. 不能用了，因为签名验证会失败
3. `isTokenExpired()` 返回 true，`validateToken()` 返回 false

</details>

---

## 下一步

👉 [第4步：实现用户登录](第4步-实现用户登录.md)

在下一步，我们将实现用户登录接口，登录成功后返回 JWT Token。
