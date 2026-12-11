package com.zc.mybackcrud.shiro;

import jakarta.servlet.ServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.session.Session;
import org.apache.shiro.session.UnknownSessionException;
import org.apache.shiro.session.mgt.SessionKey;
import org.apache.shiro.web.session.mgt.DefaultWebSessionManager;
import org.apache.shiro.web.util.WebUtils;

import java.io.Serializable;

@Slf4j
public class CustomWebSessionManager extends DefaultWebSessionManager { // 自定义SessionManager
    @Override
    protected Session retrieveSession(SessionKey sessionKey) throws UnknownSessionException { //
        Serializable sessionId = getSessionId(sessionKey); // 获取SessionId
        if (sessionId == null) { // 如果SessionId不为空
            return super.retrieveSession(sessionKey); // 调用父类方法获取Session
        }
        ServletRequest request = WebUtils.getRequest(sessionKey); // 获取请求
        String attrKey = "SHIRO_REQ_SESSION_" + sessionId; // 获取缓存的SessionKey
        if (request != null) { // 如果请求不为空
            Session cached = (Session) request.getAttribute(attrKey); // 从请求中获取缓存的Session
            if (cached != null) { // 如果缓存的Session不为空
                return cached; // 返回缓存的Session
            }
        }
        Session session = super.retrieveSession(sessionKey); // 调用父类方法获取Session
        if (request != null && session != null) { // 如果请求不为空且Session不为空
            request.setAttribute(attrKey, session); // 将Session缓存到请求中
        }
        return session; // 返回Session
    }
}
