package org.tuoyu.workflow.service.impl;

import cn.hutool.core.convert.Convert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.ui.dto.HandlerFunDto;
import org.dromara.warm.flow.ui.dto.HandlerQuery;
import org.dromara.warm.flow.ui.dto.TreeFunDto;
import org.dromara.warm.flow.ui.service.HandlerSelectService;
import org.dromara.warm.flow.ui.vo.HandlerFeedBackVo;
import org.dromara.warm.flow.ui.vo.HandlerSelectVo;
import org.springframework.stereotype.Service;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.DateUtils;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.system.api.RemoteDeptService;
import org.tuoyu.system.api.RemotePostService;
import org.tuoyu.system.api.RemoteRoleService;
import org.tuoyu.system.api.RemoteTaskAssigneeService;
import org.tuoyu.system.api.RemoteUserService;
import org.tuoyu.system.api.domain.bo.RemoteTaskAssigneeBo;
import org.tuoyu.system.api.domain.vo.RemoteDeptVo;
import org.tuoyu.system.api.domain.vo.RemoteTaskAssigneeVo;
import org.tuoyu.system.api.domain.vo.RemoteUserVo;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.enums.TaskAssigneeEnum;
import org.tuoyu.workflow.service.IFlwSpelService;
import org.tuoyu.workflow.service.IFlwTaskAssigneeService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 流程办理人 服务层实现：设计器选择办理人（用户、角色、部门、岗位、表达式）与存储标识的解析。
 * 存储标识的规则：用户为 ID 本身，角色、部门、岗位为 {@code 前缀:ID}，表达式（$ 或 # 开头）为整串
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwTaskAssigneeServiceImpl implements IFlwTaskAssigneeService, HandlerSelectService {

    private final RemoteTaskAssigneeService remoteTaskAssigneeService;
    private final RemoteUserService remoteUserService;
    private final RemoteDeptService remoteDeptService;
    private final RemoteRoleService remoteRoleService;
    private final RemotePostService remotePostService;
    private final IFlwSpelService spelService;

    /**
     * 设计器的办理人类型页签
     */
    @Override
    public List<String> getHandlerType() {
        return TaskAssigneeEnum.getAssigneeTypeList();
    }

    /**
     * 设计器选择办理人：按类型分页查询；用户、部门、岗位同时提供左侧的部门树
     */
    @Override
    public HandlerSelectVo getHandlerSelect(HandlerQuery query) {
        TaskAssigneeEnum type = TaskAssigneeEnum.fromDesc(query.getHandlerType());
        RemoteTaskAssigneeBo bo = new RemoteTaskAssigneeBo();
        bo.setHandlerCode(query.getHandlerCode());
        bo.setHandlerName(query.getHandlerName());
        bo.setGroupId(query.getGroupId());
        bo.setBeginTime(query.getBeginTime());
        bo.setEndTime(query.getEndTime());
        bo.setPage(query.getPageNum());
        bo.setPageSize(query.getPageSize());
        RemoteTaskAssigneeVo page = switch (type) {
            case USER -> remoteTaskAssigneeService.selectUsersByTaskAssigneeList(bo);
            case ROLE -> remoteTaskAssigneeService.selectRolesByTaskAssigneeList(bo);
            case DEPT -> remoteTaskAssigneeService.selectDeptsByTaskAssigneeList(bo);
            case POST -> remoteTaskAssigneeService.selectPostsByTaskAssigneeList(bo);
            case SPEL -> spelService.selectSpelByTaskAssigneeList(bo);
        };
        HandlerFunDto<RemoteTaskAssigneeVo.TaskHandler> handlerFunDto =
            new HandlerFunDto<>(page.getList(), page.getTotal());
        handlerFunDto.setStorageId(handler -> type.getCode() + handler.getStorageId());
        handlerFunDto.setHandlerCode(handler -> displayText(handler.getHandlerCode()));
        handlerFunDto.setHandlerName(handler -> displayText(handler.getHandlerName()));
        handlerFunDto.setGroupName(handler -> groupDisplayName(type, handler.getGroupName()));
        handlerFunDto.setCreateTime(handler -> DateUtils.formatLocalDateTime(handler.getCreateTime()));
        if (type.needsDeptService()) {
            TreeFunDto<RemoteDeptVo> treeFunDto = new TreeFunDto<>(remoteDeptService.selectDeptsByList());
            treeFunDto.setId(dept -> Convert.toStr(dept.getDeptId()));
            treeFunDto.setName(RemoteDeptVo::getDeptName);
            treeFunDto.setParentId(dept -> Convert.toStr(dept.getParentId()));
            return getHandlerSelectVo(handlerFunDto, treeFunDto);
        }
        return getHandlerSelectVo(handlerFunDto);
    }

    /**
     * 办理人名称回显：按类型分组各查一次名称，按传入顺序返回
     */
    @Override
    public List<HandlerFeedBackVo> handlerFeedback(List<String> storageIds) {
        if (storageIds == null || storageIds.isEmpty()) {
            return List.of();
        }
        Map<String, AssigneeRef> refs = new LinkedHashMap<>();
        for (String storageId : storageIds) {
            refs.putIfAbsent(storageId, parseStorageId(storageId));
        }
        Map<TaskAssigneeEnum, Set<String>> idsByType = groupIdentifiers(refs.values());
        Map<TaskAssigneeEnum, Map<String, String>> namesByType = new EnumMap<>(TaskAssigneeEnum.class);
        idsByType.forEach((type, identifiers) -> namesByType.put(type, queryNames(type, identifiers)));
        return storageIds.stream()
            .map(storageId -> new HandlerFeedBackVo(storageId, nameOf(refs.get(storageId), namesByType)))
            .collect(Collectors.toList());
    }

    /**
     * 把办理人存储标识转换为其中的用户：按类型分组各查一次，合并后按 equals 去重
     */
    @Override
    public List<RemoteUserVo> fetchUsersByStorageIds(String storageIds) {
        if (StringUtils.isBlank(storageIds)) {
            return List.of();
        }
        Map<TaskAssigneeEnum, Set<String>> idsByType = new EnumMap<>(TaskAssigneeEnum.class);
        for (String storageId : storageIds.split(",")) {
            AssigneeRef ref = parseStorageId(storageId.trim());
            if (ref == null || ref.type() == TaskAssigneeEnum.SPEL) {
                continue;
            }
            idsByType.computeIfAbsent(ref.type(), type -> new LinkedHashSet<>()).add(ref.identifier());
        }
        List<RemoteUserVo> users = new ArrayList<>();
        idsByType.forEach((type, identifiers) -> {
            List<Long> ids = identifiers.stream().map(Convert::toLong).filter(Objects::nonNull).toList();
            if (ids.isEmpty()) {
                return;
            }
            users.addAll(queryUsers(type, ids));
        });
        return new ArrayList<>(new LinkedHashSet<>(users));
    }

    /**
     * 解析存储标识；空白或类型不认识时为非法（记 warn 日志，由调用方跳过）
     */
    private AssigneeRef parseStorageId(String storageId) {
        if (StringUtils.isBlank(storageId)) {
            return null;
        }
        if (TaskAssigneeEnum.isSpelExpression(storageId)) {
            return new AssigneeRef(TaskAssigneeEnum.SPEL, storageId);
        }
        int separator = storageId.indexOf(':');
        try {
            if (separator < 0) {
                return new AssigneeRef(TaskAssigneeEnum.USER, storageId);
            }
            TaskAssigneeEnum type = TaskAssigneeEnum.fromCode(storageId.substring(0, separator + 1));
            String identifier = storageId.substring(separator + 1);
            return identifier.isEmpty() ? null : new AssigneeRef(type, identifier);
        } catch (ServiceException e) {
            log.warn("办理人存储标识 {} 不受支持，已跳过", storageId);
            return null;
        }
    }

    /**
     * @return 文本不为空白时原样返回，否则显示“无”
     */
    private static String displayText(String text) {
        return StringUtils.isNotBlank(text) ? text : "无";
    }

    /**
     * 用户、部门、岗位的分组是部门 ID，翻译为部门名称；其他类型没有分组
     */
    private String groupDisplayName(TaskAssigneeEnum type, String groupId) {
        if (type.needsDeptService() && StringUtils.isNotBlank(groupId)) {
            return remoteDeptService.selectDeptNameByIds(groupId);
        }
        return "默认分组";
    }

    /**
     * 把办理人按类型分组（保持出现顺序），供按类型批量查询名称
     */
    private static Map<TaskAssigneeEnum, Set<String>> groupIdentifiers(Collection<AssigneeRef> refs) {
        Map<TaskAssigneeEnum, Set<String>> idsByType = new EnumMap<>(TaskAssigneeEnum.class);
        for (AssigneeRef ref : refs) {
            if (ref != null) {
                idsByType.computeIfAbsent(ref.type(), type -> new LinkedHashSet<>()).add(ref.identifier());
            }
        }
        return idsByType;
    }

    /**
     * 按类型查询名称：表达式查备注，用户、角色、部门、岗位按 ID 查名称
     */
    private Map<String, String> queryNames(TaskAssigneeEnum type, Set<String> identifiers) {
        return switch (type) {
            case SPEL -> spelService.selectRemarksBySpels(List.copyOf(identifiers));
            case USER -> toStringKeys(remoteUserService.selectUserNicksByIds(toLongIds(identifiers)));
            case ROLE -> toStringKeys(remoteRoleService.selectRoleNamesByIds(toLongIds(identifiers)));
            case DEPT -> toStringKeys(remoteDeptService.selectDeptNamesByIds(toLongIds(identifiers)));
            case POST -> toStringKeys(remotePostService.selectPostNamesByIds(toLongIds(identifiers)));
        };
    }

    /**
     * 按类型查询其中的用户
     */
    private List<RemoteUserVo> queryUsers(TaskAssigneeEnum type, List<Long> ids) {
        return switch (type) {
            case USER -> remoteUserService.selectListByIds(ids);
            case ROLE -> remoteUserService.selectUsersByRoleIds(ids);
            case DEPT -> remoteUserService.selectUsersByDeptIds(ids);
            case POST -> remoteUserService.selectUsersByPostIds(ids);
            case SPEL -> List.of();
        };
    }

    private static String nameOf(AssigneeRef ref, Map<TaskAssigneeEnum, Map<String, String>> namesByType) {
        if (ref == null) {
            return null;
        }
        return namesByType.getOrDefault(ref.type(), Map.of()).get(ref.identifier());
    }

    private static List<Long> toLongIds(Set<String> identifiers) {
        return identifiers.stream().map(Convert::toLong).filter(Objects::nonNull).toList();
    }

    private static Map<String, String> toStringKeys(Map<Long, String> names) {
        Map<String, String> result = new LinkedHashMap<>();
        names.forEach((id, name) -> result.put(Convert.toStr(id), name));
        return result;
    }

    /**
     * 已解析的存储标识：类型与其中的标识（用户、角色等为 ID 字符串，表达式为整串）
     */
    private record AssigneeRef(TaskAssigneeEnum type, String identifier) {
    }

}
