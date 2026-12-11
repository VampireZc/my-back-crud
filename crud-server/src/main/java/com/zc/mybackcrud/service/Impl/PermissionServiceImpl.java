package com.zc.mybackcrud.service.Impl;

import com.zc.mybackcrud.mapper.PermissionMapper;
import com.zc.mybackcrud.mapper.RoleMapper;
import com.zc.mybackcrud.pojo.Permission;
import com.zc.mybackcrud.service.PermissionService;
import com.zc.mybackcrud.shiro.EmpRealm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private final PermissionMapper permissionMapper;
    private final RoleMapper roleMapper;
    private final EmpRealm empRealm;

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
            List<Integer> distinctIds = permissionIds.stream().distinct().toList();
            // 补齐权限依赖
            List<Integer> completeIds = completePermission(distinctIds);
            permissionMapper.insertRolePermissions(roleId, completeIds);
        }

        // 清空缓存
        List<Integer> ids = roleMapper.findRoleIdsByEmpIdClear(roleId);
        for (Integer id : ids){
            empRealm.clearAuthorizationCacheByEmpId(id);
        }
    }

    // 补齐权限依赖
    private List<Integer> completePermission(List<Integer> permissionIds) {
        LinkedHashSet<Integer> hashSet = new LinkedHashSet<>();
        // 拿到所有的权限
        List<Permission> list = permissionMapper.findAll();
        // 拼装成 Map<权限ID, 权限>
        Map<Integer, Permission> permissionMap = list.stream().collect(Collectors.toMap(Permission::getId, permission -> permission));
        // 拼装成 Map<模块, 权限ID>
        Map<String, Integer> moduleListMap = new HashMap<>();
        for (Permission p : list){
            if (p.getModule() != null && p.getCode() != null){
                String str = p.getModule() + ":list";
                if (str.equals(p.getCode())){
                    moduleListMap.putIfAbsent(str, p.getId());
                }
            }

        }
        for (Integer permissionId : permissionIds){
            hashSet.add(permissionId);
            // 拿到权限对象
            Permission permission = permissionMap.get(permissionId);
            // 如果权限对象不为空且有模块
            if (permission != null && permission.getModule() != null) {
                // 拿到模块ID
                Integer moduleId = moduleListMap.get(permission.getModule() + ":list");
                if (moduleId != null && !permissionIds.contains(moduleId)) {
                    hashSet.add(moduleId);
                }
            }
        }

        return new ArrayList<>(hashSet);
    }
}
