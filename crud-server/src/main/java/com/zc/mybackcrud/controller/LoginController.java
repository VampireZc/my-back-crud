package com.zc.mybackcrud.controller;


import com.zc.mybackcrud.pojo.Emp;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.service.EmpService;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.subject.Subject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class LoginController {

    @Autowired
    private EmpService empService;

    @PostMapping("/login")
    public Result login(@RequestBody Emp emp){
        // Emp loginInfo  = empService.loginInfo(emp);
        HashMap<String, Object> map = new HashMap<>();
        UsernamePasswordToken token = new UsernamePasswordToken(emp.getUsername(), emp.getPassword());
        Subject subject = SecurityUtils.getSubject();
        // 登录
        subject.login(token);
        // 获取登录信息
        Emp loginInfo = (Emp) subject.getPrincipal();
        if (loginInfo != null){
            return Result.success();
        }
        return Result.error("用户名或密码错误");
    }

    @PostMapping("/logout")
    public Result logout(){
        Subject subject = SecurityUtils.getSubject();
        subject.logout();
        return Result.success();
    }

    @GetMapping("/userinfo")
    public Result userinfo(){
        Map<String, Object> res =  empService.getUserInfo();
        return Result.success(res);
    }
}
