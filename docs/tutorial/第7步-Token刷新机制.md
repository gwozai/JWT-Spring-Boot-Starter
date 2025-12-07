# 第7步：Token 刷新机制

## 学习目标
- 理解为什么需要 Token 刷新
- 实现 Token 刷新接口
- 了解 Access Token 和 Refresh Token 的区别

---

## 1. 为什么需要 Token 刷新？

### 问题场景

假设 Token 有效期是 1 小时：
- 用户 9:00 登录，获得 Token
- 用户 9:50 还在使用系统
- 用户 10:01 发起请求 → Token 过期 → 被踢出登录

**用户体验很差！**

### 解决方案

1. **方案一**：延长 Token 有效期（不安全）
2. **方案二**：Token 刷新机制（推荐）

---

## 2. Token 刷新策略

### 2.1 单 Token 刷新（简单方案）

```
用户登录 → 获得 Token（1小时有效）
    ↓
Token 快过期时 → 调用刷新接口 → 获得新 Token
```

### 2.2 双 Token 机制（安全方案）

```
用户登录 → 获得 Access Token（15分钟）+ Refresh Token（7天）
    ↓
Access Token 过期 → 用 Refresh Token 获取新的 Access Token
    ↓
Refresh Token 过期 → 重新登录
```

本教程先实现简单方案，你可以根据需要升级到双 Token 机制。

---

## 3. 更新 JwtUtil

添加刷新 Token 的方法：

**util/JwtUtil.java**（添加以下方法）

```java
/**
 * 刷新 Token
 * 如果 Token 未过期，生成一个新的 Token
 */
public String refreshToken(String token) {
    // 检查 Token 是否有效
    if (isTokenExpired(token)) {
        throw new RuntimeException("Token 已过期，无法刷新");
    }
    
    // 获取用户名
    String username = getUsernameFromToken(token);
    
    // 生成新 Token
    return generateToken(username);
}

/**
 * 检查 Token 是否可以刷新
 * 只有在过期前 30 分钟内才允许刷新
 */
public boolean canRefresh(String token) {
    try {
        Claims claims = parseToken(token);
        Date expiration = claims.getExpiration();
        Date now = new Date();
        
        // 计算距离过期还有多少毫秒
        long timeToExpire = expiration.getTime() - now.getTime();
        
        // 如果距离过期不到 30 分钟，可以刷新
        long thirtyMinutes = 30 * 60 * 1000;
        return timeToExpire > 0 && timeToExpire < thirtyMinutes;
    } catch (Exception e) {
        return false;
    }
}

/**
 * 获取 Token 剩余有效时间（秒）
 */
public long getTokenRemainingTime(String token) {
    try {
        Claims claims = parseToken(token);
        Date expiration = claims.getExpiration();
        long remaining = expiration.getTime() - System.currentTimeMillis();
        return remaining > 0 ? remaining / 1000 : 0;
    } catch (Exception e) {
        return 0;
    }
}
```

---

## 4. 创建刷新接口

**controller/AuthController.java**（添加以下方法）

```java
/**
 * 刷新 Token
 * POST /api/auth/refresh
 * Header: Authorization: Bearer <old_token>
 */
@PostMapping("/refresh")
public ResponseEntity<Map<String, Object>> refreshToken(
        @RequestHeader("Authorization") String authHeader) {
    
    Map<String, Object> response = new HashMap<>();

    // 1. 检查 Authorization 头
    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        response.put("success", false);
        response.put("message", "请提供有效的 Token");
        return ResponseEntity.badRequest().body(response);
    }

    // 2. 提取 Token
    String oldToken = authHeader.substring(7);

    try {
        // 3. 检查是否可以刷新
        if (!jwtUtil.canRefresh(oldToken)) {
            // 检查是否已过期
            if (jwtUtil.isTokenExpired(oldToken)) {
                response.put("success", false);
                response.put("message", "Token 已过期，请重新登录");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }
            
            response.put("success", false);
            response.put("message", "Token 还未到刷新时间");
            response.put("remainingSeconds", jwtUtil.getTokenRemainingTime(oldToken));
            return ResponseEntity.badRequest().body(response);
        }

        // 4. 刷新 Token
        String newToken = jwtUtil.refreshToken(oldToken);
        String username = jwtUtil.getUsernameFromToken(newToken);

        // 5. 返回新 Token
        response.put("success", true);
        response.put("message", "Token 刷新成功");
        response.put("token", newToken);
        response.put("username", username);
        response.put("expiresIn", jwtUtil.getTokenRemainingTime(newToken));
        
        return ResponseEntity.ok(response);

    } catch (Exception e) {
        response.put("success", false);
        response.put("message", "Token 刷新失败: " + e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }
}

/**
 * 获取 Token 信息
 * GET /api/auth/token-info
 */
@GetMapping("/token-info")
public ResponseEntity<Map<String, Object>> getTokenInfo(
        @RequestHeader("Authorization") String authHeader) {
    
    Map<String, Object> response = new HashMap<>();

    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        response.put("success", false);
        response.put("message", "请提供有效的 Token");
        return ResponseEntity.badRequest().body(response);
    }

    String token = authHeader.substring(7);

    try {
        String username = jwtUtil.getUsernameFromToken(token);
        long remainingTime = jwtUtil.getTokenRemainingTime(token);
        boolean canRefresh = jwtUtil.canRefresh(token);
        boolean isExpired = jwtUtil.isTokenExpired(token);

        response.put("success", true);
        response.put("username", username);
        response.put("remainingSeconds", remainingTime);
        response.put("remainingMinutes", remainingTime / 60);
        response.put("canRefresh", canRefresh);
        response.put("isExpired", isExpired);
        
        return ResponseEntity.ok(response);

    } catch (Exception e) {
        response.put("success", false);
        response.put("message", "Token 无效: " + e.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }
}
```

---

## 5. 前端自动刷新示例

### 5.1 JavaScript 实现

```javascript
class TokenManager {
    constructor() {
        this.token = localStorage.getItem('token');
        this.refreshThreshold = 5 * 60; // 5分钟前开始刷新
    }

    // 获取 Token
    getToken() {
        return this.token;
    }

    // 设置 Token
    setToken(token) {
        this.token = token;
        localStorage.setItem('token', token);
    }

    // 清除 Token
    clearToken() {
        this.token = null;
        localStorage.removeItem('token');
    }

    // 解析 Token 获取过期时间
    getTokenExpiration() {
        if (!this.token) return null;
        
        try {
            const payload = JSON.parse(atob(this.token.split('.')[1]));
            return payload.exp * 1000; // 转换为毫秒
        } catch (e) {
            return null;
        }
    }

    // 检查是否需要刷新
    shouldRefresh() {
        const expiration = this.getTokenExpiration();
        if (!expiration) return false;
        
        const now = Date.now();
        const timeToExpire = (expiration - now) / 1000; // 秒
        
        return timeToExpire > 0 && timeToExpire < this.refreshThreshold;
    }

    // 刷新 Token
    async refreshToken() {
        if (!this.token) {
            throw new Error('没有 Token');
        }

        const response = await fetch('/api/auth/refresh', {
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${this.token}`
            }
        });

        const data = await response.json();
        
        if (data.success) {
            this.setToken(data.token);
            console.log('Token 刷新成功');
            return data.token;
        } else {
            throw new Error(data.message);
        }
    }

    // 发起请求（自动处理 Token 刷新）
    async fetch(url, options = {}) {
        // 检查是否需要刷新
        if (this.shouldRefresh()) {
            try {
                await this.refreshToken();
            } catch (e) {
                console.error('Token 刷新失败:', e);
                // 跳转到登录页
                window.location.href = '/login';
                return;
            }
        }

        // 添加 Authorization 头
        const headers = {
            ...options.headers,
            'Authorization': `Bearer ${this.token}`
        };

        const response = await fetch(url, { ...options, headers });

        // 如果返回 401，清除 Token 并跳转登录
        if (response.status === 401) {
            this.clearToken();
            window.location.href = '/login';
            return;
        }

        return response;
    }
}

// 使用示例
const tokenManager = new TokenManager();

// 登录
async function login(username, password) {
    const response = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username, password })
    });
    
    const data = await response.json();
    if (data.success) {
        tokenManager.setToken(data.token);
    }
    return data;
}

// 访问受保护接口
async function getUserInfo() {
    const response = await tokenManager.fetch('/api/user/me');
    return response.json();
}
```

### 5.2 定时刷新

```javascript
// 每 5 分钟检查一次是否需要刷新
setInterval(async () => {
    if (tokenManager.shouldRefresh()) {
        try {
            await tokenManager.refreshToken();
        } catch (e) {
            console.error('自动刷新失败:', e);
        }
    }
}, 5 * 60 * 1000);
```

---

## 6. 测试刷新机制

### 6.1 为了测试，临时修改过期时间

**application.properties**
```properties
# 临时设置为 2 分钟，方便测试
jwt.expiration=120000
```

### 6.2 测试流程

```bash
# 1. 登录获取 Token
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "admin", "password": "admin123"}' | jq -r '.token')

echo "Token: $TOKEN"

# 2. 查看 Token 信息
curl http://localhost:8080/api/auth/token-info \
  -H "Authorization: Bearer $TOKEN"

# 3. 等待 1.5 分钟后（进入可刷新窗口）
sleep 90

# 4. 刷新 Token
NEW_TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/refresh \
  -H "Authorization: Bearer $TOKEN" | jq -r '.token')

echo "新 Token: $NEW_TOKEN"

# 5. 使用新 Token 访问接口
curl http://localhost:8080/api/user/me \
  -H "Authorization: Bearer $NEW_TOKEN"
```

---

## 7. 双 Token 机制（进阶）

如果需要更安全的方案，可以实现双 Token：

```java
public class TokenPair {
    private String accessToken;   // 短期 Token（15分钟）
    private String refreshToken;  // 长期 Token（7天）
}

// 登录时返回两个 Token
public TokenPair login(String username, String password) {
    // 验证用户...
    
    String accessToken = generateAccessToken(username);  // 15分钟
    String refreshToken = generateRefreshToken(username); // 7天
    
    // 将 refreshToken 存入数据库（用于验证和撤销）
    saveRefreshToken(username, refreshToken);
    
    return new TokenPair(accessToken, refreshToken);
}

// 刷新时只需要 refreshToken
public String refresh(String refreshToken) {
    // 验证 refreshToken
    if (!isValidRefreshToken(refreshToken)) {
        throw new RuntimeException("Refresh Token 无效");
    }
    
    String username = getUsernameFromRefreshToken(refreshToken);
    return generateAccessToken(username);
}
```

---

## 8. 刷新流程图

```
┌─────────────────────────────────────────────────────────────┐
│                     用户登录                                 │
│                        ↓                                     │
│              获得 Token（1小时有效）                         │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│                   正常使用 Token                             │
│                        ↓                                     │
│              Token 剩余 < 30 分钟？                          │
│              ├─ 否 → 继续使用                                │
│              └─ 是 → 调用刷新接口                            │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│                   刷新接口                                   │
│                        ↓                                     │
│              Token 还有效？                                  │
│              ├─ 是 → 生成新 Token                            │
│              └─ 否 → 返回错误，要求重新登录                  │
└─────────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────────┐
│                   使用新 Token                               │
│              （旧 Token 仍然有效，直到过期）                 │
└─────────────────────────────────────────────────────────────┘
```

---

## 9. 小测验

1. 为什么不直接把 Token 有效期设置为 1 年？
2. `canRefresh()` 方法为什么要限制只有快过期时才能刷新？
3. 双 Token 机制中，为什么要把 Refresh Token 存入数据库？

<details>
<summary>查看答案</summary>

1. Token 有效期越长，被盗用的风险越大。如果 Token 泄露，攻击者可以使用很长时间
2. 防止频繁刷新导致 Token 泛滥，也减少服务器压力
3. 为了能够撤销 Refresh Token（比如用户修改密码后，让所有旧 Token 失效）

</details>

---

## 下一步

🎉 **恭喜你完成了 JWT 教程！**

你已经学会了：
- ✅ JWT 的原理和结构
- ✅ 使用 JJWT 库生成和验证 Token
- ✅ Spring Boot 集成 JWT 认证
- ✅ 实现登录接口
- ✅ JWT 过滤器
- ✅ 错误处理
- ✅ Token 刷新机制

### 进阶学习

- 👉 [附录A：完整项目代码](附录A-完整项目代码.md)
- 👉 [附录B：安全最佳实践](附录B-安全最佳实践.md)
- 👉 [附录C：常见问题解答](附录C-常见问题解答.md)
