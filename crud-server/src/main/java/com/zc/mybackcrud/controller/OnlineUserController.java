package com.zc.mybackcrud.controller;

import com.zc.mybackcrud.pojo.Emp;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.pojo.SessionVO;
import com.zc.mybackcrud.shiro.RedisSessionDAO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.apache.shiro.session.Session;
import org.apache.shiro.subject.SimplePrincipalCollection;
import org.apache.shiro.subject.support.DefaultSubjectContext;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collection;

@RestController
@RequiredArgsConstructor
@RequestMapping("/online")
@Slf4j
public class OnlineUserController {

    private final RedisSessionDAO redisSessionDAO;

    @GetMapping
    @RequiresPermissions("role:list")
    public Result online() {
        Collection<Session> sessions = redisSessionDAO.getActiveSessions();
        ArrayList<SessionVO> voList = new ArrayList<>();
        sessions.forEach(session -> {
            Object obj = session.getAttribute(DefaultSubjectContext.PRINCIPALS_SESSION_KEY);
            if (obj instanceof SimplePrincipalCollection principal){
                Emp emp = (Emp) principal.getPrimaryPrincipal();
                SessionVO vo = SessionVO.builder()
                        .sessionId((String) session.getId())
                        .empId(emp.getId())
                        .username(emp.getUsername())
                        .name(emp.getName())
                        .host(session.getHost())
                        .startTime(session.getStartTimestamp())
                        .lastAccessTime(session.getLastAccessTime())
                        .build();
                voList.add(vo);
            }
        });
        return Result.success(voList);
    }

    @DeleteMapping("/{sessionId}")
    @RequiresPermissions("role:delete")
    public Result forceLogout(@PathVariable String sessionId) {
        redisSessionDAO.forceLogout(sessionId);
        return Result.success();
    }
}
