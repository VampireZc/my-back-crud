package com.zc.mybackcrud.service.Impl;

import com.zc.mybackcrud.mapper.PermissionMapper;
import com.zc.mybackcrud.pojo.Permission;
import com.zc.mybackcrud.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final PermissionMapper permissionMapper;

    @Override
    public List<Permission> findAll() {
        return permissionMapper.findAll();
    }

    @Override
    public List<Integer> findIdsByRoleId(Integer roleId) {
        return permissionMapper.findIdsByRoleId(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRolePermissions(Integer roleId, List<Integer> permissionIds) {
        // 先清空该角色原有权限，再批量写入新权限（全量覆盖）
        permissionMapper.deleteByRoleId(roleId);
        if (permissionIds != null && !permissionIds.isEmpty()) {
            // TODO: 自己实现权限依赖兜底（选中某模块写权限时，自动补齐同模块的 module:list 权限 ID 并去重）
            List<Integer> distinctIds = permissionIds.stream().distinct().toList();
            permissionMapper.insertRolePermissions(roleId, distinctIds);
        }
    }
}
