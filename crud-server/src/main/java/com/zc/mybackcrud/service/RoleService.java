package com.zc.mybackcrud.service;

import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Role;

import java.util.List;

public interface RoleService {
    PageResult getRolesList(int page, int pageSize);

    void addRole(Role role);

    void updateRole(Integer id, Role role);

    boolean deleteRole(Integer id);

    List<Integer> findRoleIdsByEmpId(Integer empId);

    void assignEmpRoles(Integer empId, List<Integer> roleIds);
}
