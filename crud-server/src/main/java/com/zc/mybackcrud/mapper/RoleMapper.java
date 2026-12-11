package com.zc.mybackcrud.mapper;

import com.zc.mybackcrud.pojo.Role;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Set;

@Mapper
public interface RoleMapper {
    // 查询这个用户所拥有的角色码
    @Select(
        "select r.code from role r inner join emp_role er on r.id = er.role_id where er.emp_id = #{empId}"
    )
    Set<String> findCodesByEmpId(Integer empId);

    @Select("select id, name, code, description, create_time, update_time from role order by id asc")
    List<Role> getRolesList();

    @Insert("insert into role (name, code, description, create_time, update_time) values (#{name}, #{code}, #{description}, #{createTime}, #{updateTime})")
    void addRole(Role role);

    @Update("update role set name = #{name}, code = #{code}, description = #{description}, update_time = #{updateTime} where id = #{id}")
    void updateRole(Role role);

    @Delete("delete from role where id = #{id}")
    void deleteRole(Integer id);

    // 统计该角色下已绑定的员工数量（删除角色前校验）
    @Select("select count(*) from emp_role where role_id = #{roleId}")
    int countEmpByRoleId(Integer roleId);

    // 查询指定员工已分配的角色 ID 列表
    @Select("select role_id from emp_role where emp_id = #{empId}")
    List<Integer> findRoleIdsByEmpId(Integer empId);

    // 清空指定员工的所有角色关联
    @Delete("delete from emp_role where emp_id = #{empId}")
    void deleteEmpRolesByEmpId(Integer empId);

    // 批量为员工绑定角色
    @Insert("<script>" +
            "insert into emp_role (emp_id, role_id) values " +
            "<foreach collection='roleIds' item='roleId' separator=','>" +
            "(#{empId}, #{roleId})" +
            "</foreach>" +
            "</script>")
    void insertEmpRoles(@Param("empId") Integer empId, @Param("roleIds") List<Integer> roleIds);

    @Select("select emp_id from emp_role where role_id = #{roleId}")
    List<Integer> findRoleIdsByEmpIdClear(Integer roleId);
}
