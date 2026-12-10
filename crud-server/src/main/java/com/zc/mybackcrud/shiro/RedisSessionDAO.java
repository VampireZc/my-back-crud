package com.zc.mybackcrud.shiro;

import org.apache.shiro.session.Session;
import org.apache.shiro.session.UnknownSessionException;
import org.apache.shiro.session.mgt.eis.AbstractSessionDAO;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;

import java.io.Serializable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class RedisSessionDAO extends AbstractSessionDAO {
    public static  final String KEY_PREFIX = "shiro:session:";
    private static final Duration EXPIRE = Duration.ofMinutes(30); // 过期时间
    private final RedisTemplate<String, Object> redisTemplate;

    public RedisSessionDAO(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private String key(Serializable sessionId) {
        return KEY_PREFIX + sessionId;
    }

    @Override
    protected Serializable doCreate(Session session) { // 创建会话
        Serializable sessionId = generateSessionId(session);
        assignSessionId(session, sessionId); // 分配会话ID
        redisTemplate.opsForValue().set(key(sessionId), session, EXPIRE); // 存储会话
        return sessionId;
    }

    @Override
    protected Session doReadSession(Serializable sessionId) { // 读取会话
        if (sessionId == null) {
            return null;
        }
        return (Session) redisTemplate.opsForValue().get(key(sessionId));
    }

    @Override
    public void update(Session session) throws UnknownSessionException { // 更新会话
        if (session == null || session.getId() == null) return;
        // 每次访问刷新 TTL（滑动过期）
        redisTemplate.opsForValue().set(key(session.getId()), session, EXPIRE);
    }

    @Override
    public void delete(Session session) { // 删除会话
        if (session == null || session.getId() == null) return;
        redisTemplate.delete(key(session.getId()));
    }

    // 直接按 sessionId 踢人下线（供 OnlineUserController 调用）
    public void forceLogout(String sessionId) {
        redisTemplate.delete(key(sessionId));
    }

    @Override
    public Collection<Session> getActiveSessions() { // 获取所有会话
        List<Session> sessions = new ArrayList<>();
        ScanOptions options = ScanOptions.scanOptions().match(KEY_PREFIX + "*").count(100).build();
        try (Cursor<String> cursor = redisTemplate.scan(options)) {
            while (cursor.hasNext()) {
                Session s = (Session) redisTemplate.opsForValue().get(cursor.next());
                if (s != null) {
                    sessions.add(s);
                }
            }
        }
        return sessions;
    }
}
