package org.tuoyu.system.api;

import org.tuoyu.common.rpc.annotation.RemoteApi;
import org.tuoyu.system.api.domain.bo.RemoteSocialBo;
import org.tuoyu.system.api.domain.vo.RemoteSocialVo;

import java.util.List;

/**
 * 第三方账号绑定服务：认证服务在第三方登录与个人中心解绑时读写绑定关系
 *
 * @author tuoyu
 */
@RemoteApi
public interface RemoteSocialService {

    /**
     * 按第三方平台的唯一 ID 查询绑定
     *
     * @param authId 第三方平台的唯一 ID（来源 + 平台用户 ID）
     * @return 绑定列表；没有绑定时为空列表
     */
    List<RemoteSocialVo> selectByAuthId(String authId);

    /**
     * 按条件查询绑定（例如本人绑定的全部第三方账号）
     *
     * @param bo 查询条件（用户 ID、来源、平台唯一 ID）
     * @return 绑定列表；没有时为空列表
     */
    List<RemoteSocialVo> queryList(RemoteSocialBo bo);

    /**
     * 新增绑定
     *
     * @param bo 绑定信息
     */
    void insertByBo(RemoteSocialBo bo);

    /**
     * 更新绑定（第三方平台刷新了令牌等）
     *
     * @param bo 绑定信息
     */
    void updateByBo(RemoteSocialBo bo);

    /**
     * 删除绑定
     *
     * @param socialId 绑定 ID
     * @throws org.tuoyu.common.core.exception.ServiceException 绑定记录不存在或已解除
     */
    void deleteWithValidById(Long socialId);

}
