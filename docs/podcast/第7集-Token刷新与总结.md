# 🎙️ JWT 播客 · 第7集：Token 刷新与总结

**时长**：约 15 分钟  
**难度**：中等  
**适合**：完成前六集学习的听众

---

## 开场白

大家好！欢迎来到《JWT 从入门到精通》播客的最后一集。

经过前六集的学习，我们已经实现了一个完整的 JWT 认证系统。

今天，我们来实现最后一个功能 —— **Token 刷新**。然后，我会带大家回顾整个系列，做一个总结。

好，我们开始最后的旅程！

---

## 第一部分：为什么需要 Token 刷新？

先来说说为什么需要这个功能。

假设你的 Token 有效期是 1 小时。

用户早上 9 点登录，拿到一个 Token。他一直在用你的系统，到了 9 点 50 分，还在操作。

然后，10 点 01 分，他点了一个按钮。

结果呢？Token 过期了，系统把他踢出去了，让他重新登录。

用户会怎么想？"我明明一直在用啊，怎么突然就让我重新登录？"

这个体验很糟糕。

Token 刷新就是为了解决这个问题。在 Token 快过期的时候，自动换一个新的 Token，用户完全感知不到。

---

## 第二部分：刷新策略

Token 刷新有两种常见策略。

**策略一：单 Token 刷新**

只有一个 Token。在它快过期的时候，用它换一个新的。

优点：简单。
缺点：如果 Token 被盗，攻击者也可以刷新。

**策略二：双 Token 机制**

有两个 Token：
- Access Token：有效期短，比如 15 分钟
- Refresh Token：有效期长，比如 7 天

Access Token 过期后，用 Refresh Token 获取新的 Access Token。

优点：更安全。Access Token 有效期短，即使被盗影响也小。
缺点：复杂一些。

今天我们实现简单的单 Token 刷新。你可以根据需要升级到双 Token。

---

## 第三部分：实现刷新接口

首先，在 JwtUtil 里添加几个方法：

```java
// 刷新 Token
public String refreshToken(String token) {
    if (isTokenExpired(token)) {
        throw new RuntimeException("Token 已过期，无法刷新");
    }
    String username = getUsernameFromToken(token);
    return generateToken(username);
}

// 检查是否可以刷新（距离过期不到 30 分钟）
public boolean canRefresh(String token) {
    try {
        Claims claims = parseToken(token);
        Date expiration = claims.getExpiration();
        long timeToExpire = expiration.getTime() - System.currentTimeMillis();
        long thirtyMinutes = 30 * 60 * 1000;
        return timeToExpire > 0 && timeToExpire < thirtyMinutes;
    } catch (Exception e) {
        return false;
    }
}

// 获取剩余有效时间（秒）
public long getTokenRemainingTime(String token) {
    try {
        Date expiration = parseToken(token).getExpiration();
        long remaining = expiration.getTime() - System.currentTimeMillis();
        return remaining > 0 ? remaining / 1000 : 0;
    } catch (Exception e) {
        return 0;
    }
}
```

`canRefresh` 方法很关键。它限制只有在 Token 快过期时才能刷新。

为什么要这个限制？防止用户频繁刷新，导致 Token 泛滥。

---

## 第四部分：刷新控制器

在 AuthController 里添加刷新接口：

```java
@PostMapping("/refresh")
public ResponseEntity<Map<String, Object>> refreshToken(
        @RequestHeader("Authorization") String authHeader) {
    
    Map<String, Object> response = new HashMap<>();

    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        response.put("success", false);
        response.put("message", "请提供有效的 Token");
        return ResponseEntity.badRequest().body(response);
    }

    String oldToken = authHeader.substring(7);

    try {
        // 检查是否可以刷新
        if (!jwtUtil.canRefresh(oldToken)) {
            if (jwtUtil.isTokenExpired(oldToken)) {
                response.put("success", false);
                response.put("message", "Token 已过期，请重新登录");
                return ResponseEntity.status(401).body(response);
            }
            
            response.put("success", false);
            response.put("message", "Token 还未到刷新时间");
            return ResponseEntity.badRequest().body(response);
        }

        // 刷新 Token
        String newToken = jwtUtil.refreshToken(oldToken);

        response.put("success", true);
        response.put("message", "Token 刷新成功");
        response.put("token", newToken);
        return ResponseEntity.ok(response);

    } catch (Exception e) {
        response.put("success", false);
        response.put("message", "Token 刷新失败");
        return ResponseEntity.status(401).body(response);
    }
}
```

这个接口的逻辑是：

1. 检查 Token 是否可以刷新
2. 如果已过期，返回错误，让用户重新登录
3. 如果还没到刷新时间，也返回错误
4. 如果可以刷新，生成新 Token 返回

---

## 第五部分：前端自动刷新

后端接口有了，前端怎么用呢？

我给大家一个 JavaScript 的示例：

```javascript
class TokenManager {
    constructor() {
        this.token = localStorage.getItem('token');
    }

    // 检查是否需要刷新
    shouldRefresh() {
        if (!this.token) return false;
        
        // 解析 Token 获取过期时间
        const payload = JSON.parse(atob(this.token.split('.')[1]));
        const expiration = payload.exp * 1000;
        const now = Date.now();
        const fiveMinutes = 5 * 60 * 1000;
        
        // 距离过期不到 5 分钟，需要刷新
        return expiration - now < fiveMinutes && expiration > now;
    }

    // 刷新 Token
    async refreshToken() {
        const response = await fetch('/api/auth/refresh', {
            method: 'POST',
            headers: {
                'Authorization': `Bearer ${this.token}`
            }
        });
        
        const data = await response.json();
        if (data.success) {
            this.token = data.token;
            localStorage.setItem('token', data.token);
        }
        return data;
    }

    // 发起请求（自动刷新）
    async fetch(url, options = {}) {
        // 检查是否需要刷新
        if (this.shouldRefresh()) {
            await this.refreshToken();
        }

        // 发起请求
        return fetch(url, {
            ...options,
            headers: {
                ...options.headers,
                'Authorization': `Bearer ${this.token}`
            }
        });
    }
}
```

使用方法：

```javascript
const tokenManager = new TokenManager();

// 发起请求，自动处理 Token 刷新
const response = await tokenManager.fetch('/api/user/me');
const data = await response.json();
```

这样，前端每次发请求前都会检查 Token 是否快过期，如果是就自动刷新。用户完全感知不到。

---

## 第六部分：系列回顾

好，Token 刷新也讲完了。让我们回顾一下整个系列学到了什么。

**第 1 集：什么是 JWT**

我们用酒店房卡的例子理解了 JWT 的概念。JWT 由三部分组成：Header、Payload、Signature。

**第 2 集：搭建项目环境**

创建了 Spring Boot 项目，添加了必要的依赖，规划了目录结构。

**第 3 集：编写 JWT 工具类**

实现了 Token 的生成、解析、验证。这是整个系统的核心。

**第 4 集：实现登录接口**

用户输入用户名密码，验证通过后返回 Token。密码要用 BCrypt 加密存储。

**第 5 集：JWT 过滤器**

每个请求都经过过滤器检查 Token。验证通过后设置 SecurityContext。

**第 6 集：错误处理**

完善了错误处理，给用户友好的错误提示。

**第 7 集：Token 刷新**

实现了 Token 刷新机制，提升用户体验。

---

## 第七部分：最佳实践总结

最后，我总结一些 JWT 的最佳实践：

**安全方面**

1. 密钥要足够长，至少 64 字符
2. 密钥要保密，不要提交到代码仓库
3. 生产环境一定要用 HTTPS
4. Token 有效期不要太长，1-2 小时比较合适
5. 不要在 Token 里存敏感信息

**性能方面**

1. Token 不要太大，会增加网络开销
2. 考虑使用 Redis 缓存用户信息，减少数据库查询

**用户体验**

1. 实现 Token 刷新，避免用户频繁登录
2. 错误信息要清晰，让用户知道发生了什么
3. 前端要处理 401 错误，自动跳转登录页

**架构方面**

1. 如果是微服务架构，可以用网关统一验证 Token
2. 考虑使用 RSA 非对称加密，公钥验证更安全
3. 重要操作可以要求二次验证

---

## 结束语

好了，《JWT 从入门到精通》播客系列到这里就全部结束了。

七集内容，我们从零开始，一步一步实现了一个完整的 JWT 认证系统。

希望这个系列对你有帮助。如果你跟着做完了所有的代码，恭喜你，你已经掌握了 JWT 认证的核心知识。

接下来，你可以：

1. 把学到的知识应用到实际项目中
2. 尝试实现双 Token 机制
3. 研究 OAuth 2.0 和 OpenID Connect
4. 了解其他认证方式，比如 Session、API Key

学习永无止境，但你已经迈出了重要的一步。

感谢你的收听，我们下个系列再见！

---

**🎵 片尾曲**

*感谢收听《JWT 从入门到精通》播客*

*如果觉得有帮助，请分享给你的朋友*

*我们下个系列再见！*
