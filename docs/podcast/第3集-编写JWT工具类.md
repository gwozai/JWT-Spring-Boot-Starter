# 🎙️ JWT 播客 · 第3集：编写 JWT 工具类

**时长**：约 12 分钟  
**难度**：中等  
**适合**：跟着前两集学习的听众

---

## 开场白

嗨，大家好！欢迎回到《JWT 从入门到精通》播客。

前两集我们了解了 JWT 的原理，也搭建好了项目环境。

今天，我们要写这个项目最核心的代码 —— **JWT 工具类**。

这个工具类就像一个 Token 工厂，负责两件事：
1. **生产 Token**：用户登录成功后，给他发一个 Token
2. **验证 Token**：用户带着 Token 来访问，检查这个 Token 是不是真的

准备好了吗？我们开始写代码！

---

## 第一部分：创建 JwtUtil 类

首先，在 util 目录下创建一个 `JwtUtil.java` 文件。

这个类我们用 `@Component` 注解标记，让 Spring 管理它。

```java
@Component
public class JwtUtil {
    // 代码写在这里
}
```

然后，我们需要从配置文件读取两个参数：密钥和过期时间。

```java
@Value("${jwt.secret}")
private String secret;

@Value("${jwt.expiration}")
private long expiration;
```

`@Value` 注解会自动把 application.properties 里的值注入进来。

---

## 第二部分：生成 Token

好，现在我们来写生成 Token 的方法。

我一步一步讲，大家跟着思路走。

```java
public String generateToken(String username) {
    // 第一步：准备数据
    Map<String, Object> claims = new HashMap<>();
    claims.put("username", username);
    
    // 第二步：获取当前时间
    Date now = new Date();
    
    // 第三步：计算过期时间
    Date expiryDate = new Date(now.getTime() + expiration);
    
    // 第四步：构建 Token
    return Jwts.builder()
            .setClaims(claims)
            .setSubject(username)
            .setIssuedAt(now)
            .setExpiration(expiryDate)
            .signWith(getSigningKey(), SignatureAlgorithm.HS256)
            .compact();
}
```

我来解释一下每一步在做什么。

**第一步**，我们创建一个 Map，把想放进 Token 的数据放进去。这里我们放了用户名。

**第二步**，获取当前时间，这会作为 Token 的签发时间。

**第三步**，用当前时间加上过期时长，算出过期时间。

**第四步**，用 JJWT 库的 builder 模式构建 Token。

builder 里面这些方法的意思是：
- `setClaims`：设置自定义数据
- `setSubject`：设置主题，通常是用户标识
- `setIssuedAt`：设置签发时间
- `setExpiration`：设置过期时间
- `signWith`：用密钥签名
- `compact`：生成最终的 Token 字符串

最后调用 `compact()`，就得到了一个完整的 JWT 字符串。

---

## 第三部分：获取签名密钥

刚才代码里有个 `getSigningKey()` 方法，我们来实现它。

```java
private SecretKey getSigningKey() {
    byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
    return Keys.hmacShaKeyFor(keyBytes);
}
```

这个方法做的事情很简单：把字符串形式的密钥转换成 JJWT 需要的 SecretKey 对象。

`Keys.hmacShaKeyFor()` 是 JJWT 提供的工具方法，专门用来生成 HMAC 算法的密钥。

---

## 第四部分：解析 Token

Token 生成了，接下来我们要能解析它。

```java
private Claims parseToken(String token) {
    return Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody();
}
```

这个方法接收一个 Token 字符串，返回 Claims 对象。

Claims 就是 Token 里的载荷数据，我们可以从里面取出用户名、过期时间等信息。

注意，如果 Token 无效或者被篡改，这个方法会抛出异常。所以调用的时候要做好异常处理。

---

## 第五部分：常用的辅助方法

有了 parseToken，我们可以写几个常用的辅助方法。

**获取用户名**：

```java
public String getUsernameFromToken(String token) {
    Claims claims = parseToken(token);
    return claims.getSubject();
}
```

**检查是否过期**：

```java
public boolean isTokenExpired(String token) {
    Date expiration = parseToken(token).getExpiration();
    return expiration.before(new Date());
}
```

**验证 Token**：

```java
public boolean validateToken(String token, String username) {
    try {
        String tokenUsername = getUsernameFromToken(token);
        return tokenUsername.equals(username) && !isTokenExpired(token);
    } catch (Exception e) {
        return false;
    }
}
```

validateToken 方法做了两件事：
1. 检查 Token 里的用户名是否匹配
2. 检查 Token 是否过期

如果解析过程中出现任何异常，比如签名不对、格式错误，都会返回 false。

---

## 第六部分：完整代码回顾

好，我们把完整的 JwtUtil 类过一遍。

```java
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    // 生成 Token
    public String generateToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", username);
        
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);
        
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(getSigningKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    // 获取用户名
    public String getUsernameFromToken(String token) {
        return parseToken(token).getSubject();
    }

    // 检查是否过期
    public boolean isTokenExpired(String token) {
        return parseToken(token).getExpiration().before(new Date());
    }

    // 验证 Token
    public boolean validateToken(String token, String username) {
        try {
            String tokenUsername = getUsernameFromToken(token);
            return tokenUsername.equals(username) && !isTokenExpired(token);
        } catch (Exception e) {
            return false;
        }
    }

    // 解析 Token
    private Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSigningKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    // 获取签名密钥
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
```

代码不多，但功能完整。生成、解析、验证，都有了。

---

## 第七部分：测试一下

写完代码，我们来测试一下。

创建一个测试接口：

```java
@RestController
@RequestMapping("/api/test")
public class JwtTestController {

    @Autowired
    private JwtUtil jwtUtil;

    @GetMapping("/token")
    public Map<String, Object> generateToken(@RequestParam String username) {
        String token = jwtUtil.generateToken(username);
        
        Map<String, Object> result = new HashMap<>();
        result.put("username", username);
        result.put("token", token);
        return result;
    }
}
```

启动项目，访问：

```
http://localhost:8080/api/test/token?username=zhangsan
```

你会看到返回一个 JSON，里面有用户名和生成的 Token。

把这个 Token 复制到 jwt.io 网站上，你可以看到解码后的内容，包括用户名、签发时间、过期时间。

---

## 第八部分：常见错误

在写这个工具类的时候，有几个常见错误，我提醒一下：

**错误1：密钥太短**

如果你的 jwt.secret 少于 64 个字符，JJWT 会报错：

> WeakKeyException: The specified key byte array is not secure enough

解决方法：把密钥加长到至少 64 个字符。

**错误2：忘记加依赖**

如果报 ClassNotFoundException，说明 JJWT 依赖没加对。

记住，JJWT 需要加三个依赖：jjwt-api、jjwt-impl、jjwt-jackson。

**错误3：Token 格式错误**

如果解析时报 MalformedJwtException，说明 Token 格式不对。

检查一下 Token 是不是完整的，有没有被截断。

---

## 总结

好，我们来总结今天的内容：

1. **JwtUtil 类**：JWT 操作的核心工具类
2. **generateToken**：生成 Token，需要用户名作为参数
3. **parseToken**：解析 Token，返回 Claims
4. **validateToken**：验证 Token 是否有效
5. **getSigningKey**：把字符串密钥转换成 SecretKey

记住这个流程：

```
用户名 → generateToken() → Token 字符串
Token 字符串 → parseToken() → Claims → 用户名
```

---

## 下集预告

工具类写好了，下一集我们要实现**用户登录接口**。

用户输入用户名密码，验证通过后，调用我们刚写的 generateToken 方法，返回一个 Token 给用户。

我们下期见！

---

**🎵 片尾曲**

*感谢收听《JWT 从入门到精通》播客*
