package com.zc.mybackcrud.mapper;

import com.zc.mybackcrud.pojo.Permission;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Set;

@Mapper
public interface PermissionMapper {
    // 查询这个用户所拥有的权限码
    @Select(
            "select distinct p.code from permission p " +
                    "inner join role_permission rp on p.id = rp.permission_id " +
                    "inner join emp_role er on rp.role_id = er.role_id " +
                    "where er.emp_id = #{empId}"
    )
    Set<String> findCodesByEmpId(Integer empId);

    // 查询全部权限（按模块和 ID 排序，供前端穿梭框展示）
    @Select("select id, name, code, module, create_time from permission order by module, id")
    List<Permission> findAll();

    // 查询指定角色已分配的权限 ID 列表
    @Select("select permission_id from role_permission where role_id = #{roleId}")
    List<Integer> findIdsByRoleId(Integer roleId);

    // 清空指定角色的所有权限关联
    @Delete("delete from role_permission where role_id = #{roleId}")
    void deleteByRoleId(Integer roleId);

    // 批量为角色绑定权限
    void insertRolePermissions(@Param("roleId") Integer roleId, @Param("permissionIds") List<Integer> permissionIds);
}
