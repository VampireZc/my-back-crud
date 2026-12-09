package com.zc.mybackcrud.exception;

import com.zc.mybackcrud.pojo.Result;
import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authz.AuthorizationException;
import org.apache.shiro.authz.UnauthenticatedException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    public Result handleException(Exception e){
        System.out.println(e.getMessage());
        return Result.error("出错了，请联系管理员~");
    }

    // 截取重复的字段名和值的通用异常处理方法
    @ExceptionHandler
    public Result handleDupException(DuplicateKeyException e){
        String msg = e.getMessage();
        int i = msg.indexOf("Duplicate entry");
        String substr = msg.substring(i);
        String[] split = substr.split(" ");
        return Result.error(split[2] + "已存在");
    }

    @ExceptionHandler
    public Result AuthenticationException(AuthenticationException e){
        // 设置接口状态码
        return Result.error(200, "用户名或密码错误");
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result UnauthenticatedException(UnauthenticatedException e){
        return Result.error(401,"请先登录");
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result AuthorizationException(AuthorizationException e){
        return Result.error(403,"没有权限");
    }

}
