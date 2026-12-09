package com.zc.mybackcrud.shiro;

import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.shiro.web.filter.AccessControlFilter;

public class RestAuthcFilter extends AccessControlFilter {
    // 判断用户是否有权限访问
    @Override
    protected boolean isAccessAllowed(ServletRequest servletRequest, ServletResponse servletResponse, Object o) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(((HttpServletRequest) servletRequest).getMethod())){
            return true;
        }
        // 判断用户是否已经登录认证
        return getSubject(servletRequest, servletResponse).isAuthenticated();
    }

    // 用户没有权限时返回结果
    @Override
    protected boolean onAccessDenied(ServletRequest servletRequest, ServletResponse servletResponse) throws Exception {
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 401
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"msg\":\"未登录或登录已过期\"}");
        return false; // 拦截请求，不再往下传给 Controller
    }
}
