package com.zc.mybackcrud.service;

import com.zc.mybackcrud.pojo.Permission;

import java.util.List;

public interface PermissionService {

    List<Permission> findAll();

    List<Integer> findIdsByRoleId(Integer roleId);

    void assignRolePermissions(Integer roleId, List<Integer> permissionIds);
}
