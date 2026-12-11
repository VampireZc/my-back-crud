package com.zc.mybackcrud;

import com.zc.mybackcrud.mapper.EmpMapper;
import com.zc.mybackcrud.pojo.Emp;
import com.zc.mybackcrud.shiro.PasswordUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
class PasswordMigrateTest {

    @Autowired
    private EmpMapper empMapper;

    @Test
    void migratePlainPasswords() {
        List<Emp> list = empMapper.findWithoutSalt();
        for (Emp emp : list) {
            String salt = PasswordUtils.generateSalt();
            String rawPwd = (emp.getPassword() == null || emp.getPassword().isEmpty())
                    ? "123456" : emp.getPassword();
            String hashed = PasswordUtils.hash(rawPwd, salt);
            empMapper.updatePasswordAndSalt(emp.getId(), hashed, salt);
        }
        System.out.println("本次已迁移员工数：" + list.size());
    }
}