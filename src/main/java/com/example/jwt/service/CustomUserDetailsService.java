package com.example.jwt.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义用户详情服务
 * 模拟用户存储（实际项目中应从数据库获取）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final PasswordEncoder passwordEncoder;
    
    // 模拟用户数据库
    private final Map<String, UserDetails> users = new HashMap<>();

    @PostConstruct
    public void init() {
        initUsers();
    }

    /**
     * 初始化测试用户
     */
    private void initUsers() {
        // 管理员用户
        users.put("admin", User.builder()
                .username("admin")
                .password(passwordEncoder.encode("admin123"))
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_ADMIN"),
                        new SimpleGrantedAuthority("ROLE_USER")
                ))
                .build());

        // 普通用户
        users.put("user", User.builder()
                .username("user")
                .password(passwordEncoder.encode("user123"))
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_USER")
                ))
                .build());

        // 测试用户
        users.put("test", User.builder()
                .username("test")
                .password(passwordEncoder.encode("test123"))
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_USER")
                ))
                .build());

        log.info("已初始化 {} 个测试用户", users.size());
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserDetails user = users.get(username);
        if (user == null) {
            log.warn("用户不存在: {}", username);
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        log.debug("加载用户: {}", username);
        return user;
    }
}
