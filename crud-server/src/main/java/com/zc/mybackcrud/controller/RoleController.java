package com.zc.mybackcrud.controller;

import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.pojo.Role;
import com.zc.mybackcrud.service.PermissionService;
import com.zc.mybackcrud.service.RoleService;
import lombok.RequiredArgsConstructor;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleController {
    private final RoleService roleService;
    private final PermissionService permissionService;
    @GetMapping
    @RequiresPermissions("role:list")
    public Result getRoles(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        PageResult rolePageResult = roleService.getRolesList(page, pageSize);
        return Result.success(rolePageResult);
    }

    @PostMapping
    @RequiresPermissions("role:add")
    public Result addRole(@RequestBody Role role) {
        roleService.addRole(role);
        return Result.success();
    }

    @PutMapping("/{id}")
    @RequiresPermissions("role:update")
    public Result updateRole(@PathVariable Integer id, @RequestBody Role role) {
        roleService.updateRole(id, role);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @RequiresPermissions("role:delete")
    public Result deleteRole(@PathVariable Integer id) {
        boolean deleted = roleService.deleteRole(id);
        if (!deleted) {
            return Result.error("该角色已关联员工，无法删除");
        }
        return Result.success();
    }

    // 查询角色已分配的权限 ID 列表
    @GetMapping("/{id}/permissions")
    @RequiresPermissions("role:list")
    public Result getRolePermissions(@PathVariable Integer id) {
        List<Integer> permIds = permissionService.findIdsByRoleId(id);
        return Result.success(permIds);
    }

    // 为角色分配权限（body: {"permissionIds": [1, 2, 5]}）
    @PutMapping("/{id}/permissions")
    @RequiresPermissions("role:update")
    public Result assignRolePermissions(@PathVariable Integer id, @RequestBody Map<String, List<Integer>> body) {
        List<Integer> permissionIds = body != null ? body.get("permissionIds") : null;
        permissionService.assignRolePermissions(id, permissionIds);
        return Result.success();
    }

    // 补齐权限依赖


}
