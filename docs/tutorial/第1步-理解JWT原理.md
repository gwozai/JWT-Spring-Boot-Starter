# 第1步：理解 JWT 原理

## 学习目标
- 理解什么是 JWT
- 了解 JWT 的三个组成部分
- 能手动解码一个 JWT

---

## 1. 什么是 JWT？

想象你去酒店入住：
1. 你出示身份证（**登录**）
2. 前台验证后给你一张房卡（**JWT Token**）
3. 之后你用房卡开门，不需要每次都出示身份证（**携带 Token 访问**）
4. 房卡有有效期，过期就不能用了（**Token 过期**）

**JWT = JSON Web Token**，就是这张"房卡"。

---

## 2. JWT 长什么样？

这是一个真实的 JWT：

```
eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IuW8oOS4iSIsImlhdCI6MTUxNjIzOTAyMn0.5mhBHqs5_DTLdINd9p5m7ZJ6XD0Qi0I0PQWL9ycQa4k
```

看起来像乱码？其实它由 **3 部分** 组成，用 `.` 分隔：

```
第1部分.第2部分.第3部分
Header.Payload.Signature
头部.载荷.签名
```

---

## 3. 动手解码 JWT

### 3.1 在线解码

打开 https://jwt.io ，把上面的 JWT 粘贴进去，你会看到：

**Header（头部）**：
```json
{
  "alg": "HS256",
  "typ": "JWT"
}
```
- `alg`: 签名算法是 HS256
- `typ`: 类型是 JWT

**Payload（载荷）**：
```json
{
  "sub": "1234567890",
  "name": "张三",
  "iat": 1516239022
}
```
- `sub`: 用户ID
- `name`: 用户名
- `iat`: 签发时间（Unix 时间戳）

**Signature（签名）**：用于验证 Token 没有被篡改

### 3.2 用 Java 手动解码

```java
import java.util.Base64;

public class JwtDecode {
    public static void main(String[] args) {
        String jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IuW8oOS4iSIsImlhdCI6MTUxNjIzOTAyMn0.5mhBHqs5_DTLdINd9p5m7ZJ6XD0Qi0I0PQWL9ycQa4k";
        
        // 按 . 分割
        String[] parts = jwt.split("\\.");
        
        // Base64 解码 Header
        String header = new String(Base64.getUrlDecoder().decode(parts[0]));
        System.out.println("Header: " + header);
        
        // Base64 解码 Payload
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
        System.out.println("Payload: " + payload);
        
        // Signature 是二进制的，这里只打印原始值
        System.out.println("Signature: " + parts[2]);
    }
}
```

**运行结果**：
```
Header: {"alg":"HS256","typ":"JWT"}
Payload: {"sub":"1234567890","name":"张三","iat":1516239022}
Signature: 5mhBHqs5_DTLdINd9p5m7ZJ6XD0Qi0I0PQWL9ycQa4k
```

---

## 4. 关键概念

### 4.1 Payload 中的标准字段（Claims）

| 字段 | 全称 | 含义 | 示例 |
|-----|------|------|------|
| `sub` | Subject | 用户标识 | "user123" |
| `iat` | Issued At | 签发时间 | 1516239022 |
| `exp` | Expiration | 过期时间 | 1516242622 |
| `iss` | Issuer | 签发者 | "my-app" |
| `aud` | Audience | 接收方 | "my-api" |

### 4.2 签名的作用

```
签名 = HMAC-SHA256(
    base64(Header) + "." + base64(Payload),
    密钥
)
```

**签名能做什么**：
- ✅ 验证 Token 没有被篡改
- ✅ 验证 Token 是我们签发的

**签名不能做什么**：
- ❌ 加密数据（任何人都能解码 Payload）
- ❌ 隐藏信息

> ⚠️ **重要**：不要在 JWT 中存放密码等敏感信息！

---

## 5. 小测验

1. JWT 由哪三部分组成？
2. 如果我修改了 Payload 中的用户名，会发生什么？
3. 为什么不能在 JWT 中存放密码？

<details>
<summary>查看答案</summary>

1. Header（头部）、Payload（载荷）、Signature（签名）
2. 签名验证会失败，因为签名是根据原始 Payload 计算的
3. 因为 Payload 只是 Base64 编码，任何人都可以解码查看

</details>

---

## 下一步

👉 [第2步：创建 Spring Boot 项目](第2步-创建SpringBoot项目.md)

在下一步，我们将创建一个 Spring Boot 项目，并添加 JWT 依赖。
