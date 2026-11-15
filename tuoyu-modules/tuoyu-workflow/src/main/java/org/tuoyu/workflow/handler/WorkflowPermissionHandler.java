package org.tuoyu.workflow.handler;

import lombok.RequiredArgsConstructor;
import org.dromara.warm.flow.core.handler.PermissionHandler;
import org.springframework.stereotype.Component;
import org.tuoyu.common.core.context.UserContext;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.service.IFlwTaskAssigneeService;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 流程办理权限：当前用户能否办理任务按用户 ID 判断；设计器配置的办理人（用户、角色、部门、岗位、表达式）
 * 经 {@link IFlwTaskAssigneeService} 统一转换为用户 ID
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@Component
public class WorkflowPermissionHandler implements PermissionHandler {

    private final IFlwTaskAssigneeService taskAssigneeService;

    /**
     * @return 当前用户的权限标识（用户 ID 字符串），没有登录用户时为 [null]
     */
    @Override
    public List<String> permissions() {
        return Collections.singletonList(UserContext.userIdString());
    }

    /**
     * @return 当前办理人（用户 ID 字符串），没有登录用户时为 null
     */
    @Override
    public String getHandler() {
        return UserContext.userIdString();
    }

    /**
     * 把设计器配置的办理人转换为用户 ID 列表（角色、部门、岗位展开为其中的用户，表达式求值后展开）
     *
     * @param permissions 办理人存储标识列表
     * @return 用户 ID 字符串列表，入参为空时原样返回
     */
    @Override
    public List<String> convertPermissions(List<String> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return permissions;
        }
        return taskAssigneeService.fetchUsersByStorageIds(String.join(",", permissions)).stream()
            .map(user -> Objects.toString(user.getUserId(), null))
            .toList();
    }

}
