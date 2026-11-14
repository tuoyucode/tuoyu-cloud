package org.tuoyu.system.dubbo;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.tuoyu.system.api.RemoteSocialService;
import org.tuoyu.system.api.domain.bo.RemoteSocialBo;
import org.tuoyu.system.api.domain.vo.RemoteSocialVo;
import org.tuoyu.system.domain.bo.SysSocialBo;
import org.tuoyu.system.domain.vo.SysSocialVo;
import org.tuoyu.system.service.ISysSocialService;

import java.util.List;

/**
 * 第三方账号绑定服务的跨模块实现。查询结果连同令牌转给认证服务（跨模块转换不经 JSON，不裁剪令牌）
 *
 * @author tuoyu
 */
@RequiredArgsConstructor
@Service
public class RemoteSocialServiceImpl implements RemoteSocialService {

    private final ISysSocialService socialService;

    @Override
    public List<RemoteSocialVo> selectByAuthId(String authId) {
        return socialService.selectByAuthId(authId).stream().map(RemoteSocialServiceImpl::toRemoteVo).toList();
    }

    @Override
    public List<RemoteSocialVo> queryList(RemoteSocialBo bo) {
        return socialService.queryList(toSysBo(bo)).stream().map(RemoteSocialServiceImpl::toRemoteVo).toList();
    }

    @Override
    public void insertByBo(RemoteSocialBo bo) {
        socialService.insertByBo(toSysBo(bo));
    }

    @Override
    public void updateByBo(RemoteSocialBo bo) {
        socialService.updateByBo(toSysBo(bo));
    }

    @Override
    public void deleteWithValidById(Long socialId) {
        socialService.deleteWithValidById(socialId);
    }

    /**
     * 绑定视图转跨模块对象（含令牌）
     */
    private static RemoteSocialVo toRemoteVo(SysSocialVo vo) {
        RemoteSocialVo remote = new RemoteSocialVo();
        remote.setId(vo.getId());
        remote.setUserId(vo.getUserId());
        remote.setAuthId(vo.getAuthId());
        remote.setSource(vo.getSource());
        remote.setAccessToken(vo.getAccessToken());
        remote.setExpireIn(vo.getExpireIn());
        remote.setRefreshToken(vo.getRefreshToken());
        remote.setOpenId(vo.getOpenId());
        remote.setUserName(vo.getUserName());
        remote.setNickName(vo.getNickName());
        remote.setEmail(vo.getEmail());
        remote.setAvatar(vo.getAvatar());
        remote.setAccessCode(vo.getAccessCode());
        remote.setUnionId(vo.getUnionId());
        remote.setScope(vo.getScope());
        remote.setTokenType(vo.getTokenType());
        remote.setIdToken(vo.getIdToken());
        remote.setMacAlgorithm(vo.getMacAlgorithm());
        remote.setMacKey(vo.getMacKey());
        remote.setCode(vo.getCode());
        remote.setOauthToken(vo.getOauthToken());
        remote.setOauthTokenSecret(vo.getOauthTokenSecret());
        return remote;
    }

    /**
     * 跨模块对象转系统侧请求对象
     */
    private static SysSocialBo toSysBo(RemoteSocialBo bo) {
        SysSocialBo sys = new SysSocialBo();
        sys.setId(bo.getId());
        sys.setAuthId(bo.getAuthId());
        sys.setSource(bo.getSource());
        sys.setAccessToken(bo.getAccessToken());
        sys.setExpireIn(bo.getExpireIn());
        sys.setRefreshToken(bo.getRefreshToken());
        sys.setOpenId(bo.getOpenId());
        sys.setUserId(bo.getUserId());
        sys.setAccessCode(bo.getAccessCode());
        sys.setUnionId(bo.getUnionId());
        sys.setScope(bo.getScope());
        sys.setUserName(bo.getUserName());
        sys.setNickName(bo.getNickName());
        sys.setEmail(bo.getEmail());
        sys.setAvatar(bo.getAvatar());
        sys.setTokenType(bo.getTokenType());
        sys.setIdToken(bo.getIdToken());
        sys.setMacAlgorithm(bo.getMacAlgorithm());
        sys.setMacKey(bo.getMacKey());
        sys.setCode(bo.getCode());
        sys.setOauthToken(bo.getOauthToken());
        sys.setOauthTokenSecret(bo.getOauthTokenSecret());
        return sys;
    }

}
