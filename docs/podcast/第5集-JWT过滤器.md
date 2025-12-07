# 🎙️ JWT 播客 · 第5集：JWT 过滤器

**时长**：约 15 分钟  
**难度**：中等偏上  
**适合**：跟着前几集学习的听众

---

## 开场白

大家好！欢迎回到《JWT 从入门到精通》播客。

上一集我们实现了登录接口，用户可以拿到 Token 了。

但是，光有 Token 还不够。我们还需要验证用户带来的 Token 是不是有效的。

今天，我们要实现整个 JWT 认证系统的**核心组件** —— **JWT 过滤器**。

这一集内容比较重要，建议大家认真听。

好，我们开始！

---

## 第一部分：什么是过滤器？

在讲代码之前，我先解释一下什么是过滤器。

想象一下机场安检。

每个乘客进入候机区之前，都要经过安检。安检员会检查你的证件、行李，确认没问题才放你进去。

过滤器就是代码世界里的"安检员"。

每个 HTTP 请求进入你的应用之前，都会经过一系列过滤器。过滤器可以检查请求、修改请求，甚至拒绝请求。

在 Spring Security 里，有一条过滤器链。请求进来后，会依次经过这些过滤器：

```
请求 → 过滤器1 → 过滤器2 → 过滤器3 → ... → 控制器
```

我们要做的，就是在这条链里加入一个 JWT 过滤器，专门检查 Token。

---

## 第二部分：JWT 过滤器的职责

我们的 JWT 过滤器要做什么呢？

1. **检查请求头**：看看有没有 Authorization 头
2. **提取 Token**：从 Authorization 头里取出 Token
3. **验证 Token**：检查 Token 是否有效、是否过期
4. **设置认证信息**：如果 Token 有效，告诉 Spring Security "这个用户已认证"

如果 Token 无效或者没有 Token，过滤器不会拦截请求，而是让后续的 Security 过滤器来处理。

---

## 第三部分：编写过滤器

好，我们来写代码。

创建 `JwtAuthenticationFilter.java`：

```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // 第一步：获取 Authorization 头
        String authHeader = request.getHeader("Authorization");

        // 第二步：检查是否是 Bearer Token
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            
            // 第三步：提取 Token
            String token = authHeader.substring(7);

            try {
                // 第四步：解析 Token，获取用户名
                String username = jwtUtil.getUsernameFromToken(token);

                // 第五步：检查 Token 是否过期
                if (!jwtUtil.isTokenExpired(token)) {
                    
                    // 第六步：创建认证对象
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    username, null, new ArrayList<>()
                            );

                    // 第七步：设置到 SecurityContext
                    SecurityContextHolder.getContext()
                            .setAuthentication(authentication);
                }
            } catch (Exception e) {
                // Token 无效，不做处理，让后续过滤器处理
            }
        }

        // 第八步：继续执行后续过滤器
        filterChain.doFilter(request, response);
    }
}
```

代码有点长，我一步一步解释。

---

## 第四部分：代码详解

**OncePerRequestFilter**

我们的过滤器继承了 `OncePerRequestFilter`。

这个类保证每个请求只经过这个过滤器一次。为什么要这样？因为在某些情况下，一个请求可能会被转发多次，我们不希望重复验证。

**获取 Authorization 头**

```java
String authHeader = request.getHeader("Authorization");
```

HTTP 请求头里有一个叫 Authorization 的字段，Token 就放在这里。

**检查 Bearer 前缀**

```java
if (authHeader != null && authHeader.startsWith("Bearer ")) {
```

按照规范，Token 应该以 "Bearer " 开头。注意 Bearer 后面有个空格。

完整的格式是：`Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...`

**提取 Token**

```java
String token = authHeader.substring(7);
```

去掉前面的 "Bearer "（7个字符），剩下的就是 Token。

**创建认证对象**

```java
UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(
                username, null, new ArrayList<>()
        );
```

这个对象代表"已认证的用户"。三个参数分别是：
- 用户名
- 密码（我们不需要，填 null）
- 权限列表（暂时为空）

**设置到 SecurityContext**

```java
SecurityContextHolder.getContext().setAuthentication(authentication);
```

SecurityContext 是 Spring Security 存储认证信息的地方。

把认证对象放进去后，后续的代码就可以通过 `SecurityContextHolder.getContext().getAuthentication()` 获取当前用户信息。

**继续执行**

```java
filterChain.doFilter(request, response);
```

不管 Token 验证成功还是失败，都要调用这行代码，让请求继续往下走。

---

## 第五部分：注册过滤器

过滤器写好了，还要把它注册到 Spring Security 的过滤器链里。

修改 SecurityConfig：

```java
@Autowired
private JwtAuthenticationFilter jwtAuthenticationFilter;

@Bean
public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**").permitAll()
            .requestMatchers("/api/user/**").authenticated()  // 需要认证
            .anyRequest().authenticated()
        )
        .sessionManagement(session -> 
            session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        )
        // 关键：添加 JWT 过滤器
        .addFilterBefore(
            jwtAuthenticationFilter, 
            UsernamePasswordAuthenticationFilter.class
        );

    return http.build();
}
```

`addFilterBefore` 的意思是：把我们的 JWT 过滤器放在 UsernamePasswordAuthenticationFilter 之前。

为什么要放在前面？因为我们要在 Spring Security 的默认认证之前，先用 JWT 完成认证。

---

## 第六部分：创建受保护的接口

现在我们来创建一个需要认证才能访问的接口。

```java
@RestController
@RequestMapping("/api/user")
public class UserController {

    @GetMapping("/me")
    public Map<String, Object> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext()
                .getAuthentication();
        
        Map<String, Object> result = new HashMap<>();
        result.put("username", auth.getName());
        result.put("message", "你已成功访问受保护的接口！");
        return result;
    }
}
```

这个接口从 SecurityContext 里获取当前用户信息，然后返回。

---

## 第七部分：测试

好，我们来测试一下。

**测试1：不带 Token 访问**

```bash
curl http://localhost:8080/api/user/me
```

结果：返回 403 Forbidden。

因为没有 Token，过滤器没有设置认证信息，Spring Security 拒绝了请求。

**测试2：先登录，再访问**

```bash
# 登录获取 Token
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username": "admin", "password": "admin123"}'

# 假设返回的 Token 是 eyJhbGciOiJIUzI1NiJ9...

# 带 Token 访问
curl http://localhost:8080/api/user/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9..."
```

结果：

```json
{
  "username": "admin",
  "message": "你已成功访问受保护的接口！"
}
```

成功了！Token 验证通过，我们拿到了用户信息。

---

## 第八部分：执行流程回顾

让我们回顾一下整个流程：

```
1. 用户发送请求，带着 Authorization: Bearer xxx

2. JwtAuthenticationFilter 拦截请求
   - 提取 Token
   - 验证 Token
   - 设置 SecurityContext

3. Spring Security 检查 SecurityContext
   - 有认证信息 → 放行
   - 没有认证信息 → 返回 403

4. 请求到达 Controller
   - 从 SecurityContext 获取用户信息
   - 处理业务逻辑
   - 返回响应
```

---

## 第九部分：常见问题

**问题1：为什么返回 403 而不是 401？**

默认情况下，Spring Security 对未认证的请求返回 403。

如果你想返回 401，需要自定义 AuthenticationEntryPoint。我们下一集会讲。

**问题2：Token 放在哪里？**

标准做法是放在 Authorization 头里，格式是 `Bearer <token>`。

也有人放在 Cookie 里，或者放在请求参数里。但 Authorization 头是最规范的做法。

**问题3：每个请求都要验证 Token 吗？**

是的。因为 JWT 是无状态的，服务器不保存任何会话信息。每次请求都要验证 Token。

这也是 JWT 的优点之一：服务器不需要维护会话状态，更容易水平扩展。

---

## 总结

今天我们实现了 JWT 认证的核心组件 —— 过滤器。

关键点：

1. **继承 OncePerRequestFilter**：保证每个请求只处理一次
2. **提取 Token**：从 Authorization 头获取
3. **验证 Token**：用 JwtUtil 解析和验证
4. **设置 SecurityContext**：让 Spring Security 知道用户已认证
5. **注册过滤器**：用 addFilterBefore 添加到过滤器链

---

## 下集预告

现在基本功能都有了。但是，错误处理还不够友好。

比如 Token 过期了，用户只会看到一个 403 错误，不知道是什么原因。

下一集，我们来完善**错误处理**，给用户更友好的错误提示。

我们下期见！

---

**🎵 片尾曲**

*感谢收听《JWT 从入门到精通》播客*
