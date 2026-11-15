package org.tuoyu.workflow.service;

import org.tuoyu.system.api.domain.vo.RemoteUserVo;

import java.util.List;

/**
 * 流程办理人 服务层：解析设计器配置的办理人存储标识
 *
 * @author tuoyu
 */
public interface IFlwTaskAssigneeService {

    /**
     * 把办理人存储标识（用户、角色、部门、岗位、表达式）转换为其中的用户
     *
     * @param storageIds 逗号分隔的存储标识
     * @return 用户列表（按用户去重），入参为空白或没有可识别的标识时为空列表
     */
    List<RemoteUserVo> fetchUsersByStorageIds(String storageIds);

}
