package com.zc.mybackcrud.controller;

import com.zc.mybackcrud.pojo.Permission;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final PermissionService permissionService;

    // 查询全部权限列表（供前端角色分配权限穿梭框展示）
    @GetMapping
    @RequiresPermissions("role:list")
    public Result listPermissions() {
        List<Permission> list = permissionService.findAll();
        return Result.success(list);
    }
}
