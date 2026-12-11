package com.zc.mybackcrud.shiro;

import com.zc.mybackcrud.mapper.EmpMapper;
import com.zc.mybackcrud.mapper.PermissionMapper;
import com.zc.mybackcrud.mapper.RoleMapper;
import com.zc.mybackcrud.pojo.Emp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authc.AuthenticationException;
import org.apache.shiro.authc.AuthenticationInfo;
import org.apache.shiro.authc.AuthenticationToken;
import org.apache.shiro.authc.SimpleAuthenticationInfo;
import org.apache.shiro.authz.AuthorizationInfo;
import org.apache.shiro.authz.SimpleAuthorizationInfo;
import org.apache.shiro.cache.Cache;
import org.apache.shiro.lang.util.ByteSource;
import org.apache.shiro.realm.AuthenticatingRealm;
import org.apache.shiro.realm.AuthorizingRealm;
import org.apache.shiro.subject.PrincipalCollection;
import org.springframework.beans.factory.annotation.Autowired;

@Slf4j
public class EmpRealm extends AuthorizingRealm {

    @Autowired
    private EmpMapper empMapper;
    @Autowired
    private RoleMapper roleMapper;
    @Autowired
    private PermissionMapper permissionMapper;

    // 认证你是谁
    @Override
    protected AuthenticationInfo doGetAuthenticationInfo(AuthenticationToken token) throws AuthenticationException {
        String username = (String) token.getPrincipal();
        log.info("username: {}", username);
        Emp emp = empMapper.findByUsername(username);
        if (emp == null){
            return null;
        }
        if (emp.getSalt() == null) {
            throw new AuthenticationException("账号密码未初始化，请联系管理员");
        }
        // 返回认证信息
        return new SimpleAuthenticationInfo(
                emp,
                emp.getPassword(),
                ByteSource.Util.bytes(emp.getSalt()),
                getName()
        );
    }


    // 授权你干啥

    @Override
    protected AuthorizationInfo doGetAuthorizationInfo(PrincipalCollection principals) {
        Emp emp = (Emp) principals.getPrimaryPrincipal();
        log.info("【查库加载授权】empId={}", emp.getId());
        SimpleAuthorizationInfo info = new SimpleAuthorizationInfo();
        // 设置角色
        info.setRoles(roleMapper.findCodesByEmpId(emp.getId()));
        // 设置权限
        info.setStringPermissions(permissionMapper.findCodesByEmpId(emp.getId()));
        return info;
    }

    @Override
    protected Object getAuthorizationCacheKey(PrincipalCollection principals) {
        Emp emp = (Emp) principals.getPrimaryPrincipal();
        return String.valueOf(emp.getId());
    }

    public void clearAuthorizationCacheByEmpId(Integer empId){
        if (empId == null) return;
        Cache<Object, AuthorizationInfo> cache = getAuthorizationCache();
        if (cache != null){
            cache.remove(String.valueOf(empId));
        }
    }
}
