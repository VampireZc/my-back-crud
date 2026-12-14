package com.zc.mybackcrud.config;

import com.zc.mybackcrud.shiro.*;
import com.zc.mybackcrud.shiro.redis.RedisCacheManager;
import jakarta.servlet.Filter;
import org.apache.shiro.authc.credential.HashedCredentialsMatcher;
import org.apache.shiro.spring.security.interceptor.AuthorizationAttributeSourceAdvisor;
import org.apache.shiro.spring.web.ShiroFilterFactoryBean;
import org.apache.shiro.web.mgt.DefaultWebSecurityManager;
import org.apache.shiro.web.servlet.SimpleCookie;
import org.apache.shiro.web.session.mgt.DefaultWebSessionManager;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class ShiroConfig {

    // 2. 配置 Shiro 的过滤器
    @Bean
    public ShiroFilterFactoryBean shiroFilterFactoryBean(@Lazy DefaultWebSecurityManager securityManager) {
        ShiroFilterFactoryBean factory = new ShiroFilterFactoryBean();
        factory.setSecurityManager(securityManager);

        // 用我们自己的 RestAuthcFilter 覆盖掉默认的 authc
        // ⚠️ 必须在这里直接 new，绝不能给 RestAuthcFilter 加 @Component，否则 Spring Boot 会把它注册成全局过滤器把 /login 也拦掉！
        Map<String, Filter> filters = new LinkedHashMap<>();
        filters.put("authc", new RestAuthcFilter());
        factory.setFilters(filters);

        // URL 拦截规则：必须用 LinkedHashMap（有序，从上往下匹配，越具体越靠前！）
        Map<String, String> rules = new LinkedHashMap<>();
        rules.put("/login", "anon");   // 登录接口允许匿名访问
        // ⚠️ 不要把 /logout 配成内置 "logout" 过滤器（它会 302 跳转），留给下面 /** 走 authc 进入我们的 LoginController
        rules.put("/**", "authc");     // 其余所有接口（含 /logout、/userinfo）必须登录后才能访问
        factory.setFilterChainDefinitionMap(rules);

        return factory;
    }

    // 4. 开启 @RequiresPermissions / @RequiresRoles 注解支持
    @Bean
    public AuthorizationAttributeSourceAdvisor authorizationAttributeSourceAdvisor(@Lazy DefaultWebSecurityManager securityManager) {
        AuthorizationAttributeSourceAdvisor advisor = new AuthorizationAttributeSourceAdvisor();
        advisor.setSecurityManager(securityManager);
        return advisor;
    }

    // 3. 配置 RedisSessionDAO
    @Bean
    public RedisSessionDAO redisSessionDAO(
            @Qualifier("shiroRedisTemplate") RedisTemplate<String, Object> shiroRedisTemplate) {
        return new RedisSessionDAO(shiroRedisTemplate);
    }

    // 5. 配置 Session 管理器
    @Bean
    public DefaultWebSessionManager sessionManager(RedisSessionDAO redisSessionDAO) {
        CustomWebSessionManager manager = new CustomWebSessionManager();
        manager.setSessionDAO(redisSessionDAO);
        manager.setGlobalSessionTimeout(30 * 60 * 1000L); // 30 分钟
        // ⚠️ 去掉 URL 后面的 ;JSESSIONID=xxx
        manager.setSessionIdUrlRewritingEnabled(false);
        // ⚠️ 避坑：改用独立 Cookie 名，避免和 Tomcat 自身的 JSESSIONID 冲突
        SimpleCookie cookie = new SimpleCookie("CRUD_SID");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(-1); // 浏览器关闭过期
        manager.setSessionIdCookie(cookie);
        manager.setSessionIdCookieEnabled(true);
        return manager;
    }

    // 6. 配置 SecurityManager
    @Bean
    public DefaultWebSecurityManager securityManager(
            EmpRealm empRealm,
            DefaultWebSessionManager sessionManager
    ) {
        DefaultWebSecurityManager manager = new DefaultWebSecurityManager();
        manager.setRealm(empRealm);
        manager.setSessionManager(sessionManager);
        return manager;
    }

    @Bean
    public RedisCacheManager redisCacheManager(
            @Qualifier("shiroRedisTemplate") RedisTemplate<String, Object> shiroRedisTemplate) {
        return new RedisCacheManager(shiroRedisTemplate);
    }

    @Bean
    public EmpRealm empRealm(RedisCacheManager redisCacheManager) {
        EmpRealm realm = new EmpRealm();
        realm.setAuthorizationCachingEnabled(true);
        realm.setAuthorizationCacheName("authz");      // Redis Key 将变为 shiro:cache:authz:<empId>
        realm.setAuthenticationCachingEnabled(false);  // 认证不缓存，保证密码修改/账号禁用实时校验
        realm.setCacheManager(redisCacheManager);

        HashedCredentialsMatcher matcher = new HashedCredentialsMatcher();
        matcher.setHashAlgorithmName(PasswordUtils.ALGORITHM); // "SHA-256"
        matcher.setHashIterations(PasswordUtils.ITERATIONS);   // 1024
        matcher.setStoredCredentialsHexEncoded(true);
        realm.setCredentialsMatcher(matcher);// 对应 .toHex()

        return realm;
    }

}
