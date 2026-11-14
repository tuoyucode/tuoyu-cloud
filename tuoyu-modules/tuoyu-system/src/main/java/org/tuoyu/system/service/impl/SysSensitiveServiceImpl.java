package org.tuoyu.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.common.sensitive.core.SensitiveService;

/**
 * 脱敏判断：字段上的 {@code @Sensitive(roleKey = …, perms = …)} 列出能看原文的角色与权限，
 * 满足其一即看原文；没有给出或给出但不满足时，只有超级管理员看原文
 *
 * @author tuoyu
 */
@Service
public class SysSensitiveServiceImpl implements SensitiveService {

    @Override
    public boolean isSensitive(String[] roleKey, String[] perms) {
        // 未登录（例如匿名接口）：一律脱敏
        if (!UserContext.isLoggedIn()) {
            return true;
        }
        if (hasText(roleKey) && hasText(perms)) {
            // 角色与权限都给出：两者都满足才不脱敏
            if (StpUtil.hasRoleOr(roleKey) && StpUtil.hasPermissionOr(perms)) {
                return false;
            }
        } else if (hasText(roleKey)) {
            if (StpUtil.hasRoleOr(roleKey)) {
                return false;
            }
        } else if (hasText(perms)) {
            if (StpUtil.hasPermissionOr(perms)) {
                return false;
            }
        }
        // 条件没给出、或给出但不满足：超级管理员看原文
        return !UserContext.isSuperAdmin();
    }

    private static boolean hasText(String[] values) {
        return values != null && values.length > 0;
    }

}
