package com.zc.mybackcrud.controller;

import com.zc.mybackcrud.pojo.Emp;
import com.zc.mybackcrud.pojo.EnumClazz;
import com.zc.mybackcrud.pojo.PageResult;
import com.zc.mybackcrud.pojo.Result;
import com.zc.mybackcrud.service.EmpService;
import com.zc.mybackcrud.service.RoleService;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
public class EmpController {
    @Autowired
    private EmpService empService;

    @Autowired
    private RoleService roleService;

    // emps?name=张&gender=1&begin=2007-09-01&end=2022-09-01&page=1&pageSize=10

    @GetMapping("/emps")
    @RequiresPermissions("emp:list")
    public Result pageQuery(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            String name, Integer gender,
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate begin,
            @DateTimeFormat(pattern= "yyyy-MM-dd") LocalDate end
            ){
        PageResult res = empService.findAll(page, pageSize, name, gender, begin, end);
        return Result.success(res);
    }

    // ids=1,2,3
    @DeleteMapping("/emps")
    @RequiresPermissions("emp:delete")
    // @RequestParam("ids") List<Integer> ids 如果设置这样的话就不需要手动转换
    public Result delete(String ids){
        empService.deleteById(ids);
        return Result.success();
    }

    // 添加员工
    @PostMapping("/emps")
    @RequiresPermissions("emp:add")
    public Result add(@RequestBody Emp emp){
        empService.insertEmp(emp);
        return Result.success();
    }

    // 修改员工
    @PutMapping("/emps")
    @RequiresPermissions("emp:update")
    public Result update(@RequestBody Emp emp){
        empService.updateEmp(emp);
        return Result.success();
    }

    // 查询员工

    @GetMapping("/emps/{id}")
    @RequiresPermissions("emp:list")
    public Result findById(@PathVariable Integer id){
        Emp emp = empService.findById(id);
        return Result.success(emp);
    }

    // 一次查员工信息与员工经历

    @GetMapping("/emps/exp/{id}")
    @RequiresPermissions("emp:list")
    public Result findByIdWithExp(@PathVariable Integer id){
        Emp emp = empService.findByExp(id);
        return Result.success(emp);
    }

    // 只返回员工名字与id

    @GetMapping("/emps/simple")
    @RequiresPermissions("emp:list")
    public Result findSimple(){
        EnumClazz enumClazz = empService.findSimple();
        return Result.success(enumClazz);
    }

    // 查询员工已分配的角色 ID 列表
    @GetMapping("/emps/{empId}/roles")
    @RequiresPermissions("role:list")
    public Result getEmpRoles(@PathVariable Integer empId){
        List<Integer> roleIds = roleService.findRoleIdsByEmpId(empId);
        return Result.success(roleIds);
    }

    // 为员工分配角色（body: {"roleIds": [1, 2]}）
    @PutMapping("/emps/{empId}/roles")
    @RequiresPermissions("role:update")
    public Result assignEmpRoles(@PathVariable Integer empId, @RequestBody Map<String, List<Integer>> body){
        List<Integer> roleIds = body != null ? body.get("roleIds") : null;
        roleService.assignEmpRoles(empId, roleIds);
        return Result.success();
    }

}
