package com.zc.mybackcrud.service.Impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.zc.mybackcrud.mapper.PermissionMapper;
import com.zc.mybackcrud.mapper.RoleMapper;
import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Role;
import com.zc.mybackcrud.service.RoleService;
import com.zc.mybackcrud.shiro.EmpRealm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;
    private final EmpRealm empRealm;

    @Override
    public PageResult getRolesList(int page, int pageSize) {
        PageHelper.startPage(page, pageSize);
        List<Role> list = roleMapper.getRolesList();
        Page<Role> p = (Page<Role>) list;
        return new PageResult(p.getTotal(), p.getResult());

    }

    @Override
    public void addRole(Role role) {
        LocalDateTime now = LocalDateTime.now();
        role.setCreateTime(now);
        role.setUpdateTime(now);
        roleMapper.addRole(role);
    }

    @Override
    public void updateRole(Integer id, Role role) {
        role.setId(id);
        role.setUpdateTime(LocalDateTime.now());
        roleMapper.updateRole(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRole(Integer id) {
        // 有员工关联该角色时禁止删除
        if (roleMapper.countEmpByRoleId(id) > 0) {
            return false;
        }
        // 先清理该角色在中间表中的权限关联，再删除角色本身
        permissionMapper.deleteByRoleId(id);
        roleMapper.deleteRole(id);
        return true;
    }

    @Override
    public List<Integer> findRoleIdsByEmpId(Integer empId) {
        return roleMapper.findRoleIdsByEmpId(empId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignEmpRoles(Integer empId, List<Integer> roleIds) {
        // 先清空该员工原有角色，再批量写入新角色（全量覆盖）
        roleMapper.deleteEmpRolesByEmpId(empId);
        if (roleIds != null && !roleIds.isEmpty()) {
            List<Integer> distinctIds = roleIds.stream().distinct().toList();
            roleMapper.insertEmpRoles(empId, distinctIds);
        }

        // 清空缓存
        empRealm.clearAuthorizationCacheByEmpId(empId);
    }

}
