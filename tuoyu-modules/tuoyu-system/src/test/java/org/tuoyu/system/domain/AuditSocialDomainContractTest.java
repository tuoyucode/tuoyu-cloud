package org.tuoyu.system.domain;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tuoyu.common.core.validate.OnCreate;
import org.tuoyu.common.core.validate.OnUpdate;
import org.tuoyu.system.api.domain.bo.RemoteMenuBo;
import org.tuoyu.system.domain.bo.SysSocialBo;
import org.tuoyu.system.domain.bo.SysTenantPackageBo;
import org.tuoyu.system.domain.vo.SysSocialVo;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 第三方账号、菜单登记、套餐等数据类的契约
 */
@DisplayName("数据类契约：第三方账号、菜单登记、套餐")
class AuditSocialDomainContractTest {

    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private static Set<String> messages(Object bo, Class<?>... groups) {
        return VALIDATOR.validate(bo, groups).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    @Test
    @DisplayName("第三方账号视图：令牌类字段不输出到 JSON，其余字段照常")
    void socialVoJson() throws Exception {
        SysSocialVo vo = new SysSocialVo();
        vo.setId(1L);
        vo.setSource("gitee");
        vo.setAccessToken("at");
        vo.setRefreshToken("rt");
        vo.setAccessCode("ac");
        vo.setIdToken("it");
        vo.setMacKey("mk");
        vo.setCode("c");
        vo.setOauthToken("ot");
        vo.setOauthTokenSecret("ots");
        vo.setNickName("n");
        String json = JsonMapper.builder().build().writeValueAsString(vo);
        assertThat(json).contains("\"source\":\"gitee\"").contains("\"nickName\":\"n\"")
            .doesNotContain("accessToken").doesNotContain("refreshToken").doesNotContain("accessCode")
            .doesNotContain("idToken").doesNotContain("macKey").doesNotContain("\"code\"")
            .doesNotContain("oauthToken").doesNotContain("oauthTokenSecret");
    }

    @Test
    @DisplayName("第三方账号请求体：绑定与更新时必填项（用户 ID 是数字，按非空校验）")
    void socialBoValidation() {
        assertThat(messages(new SysSocialBo(), OnCreate.class)).containsExactlyInAnyOrder(
            "的唯一ID不能为空", "用户来源不能为空", "用户的授权令牌不能为空", "用户的 ID不能为空");
        assertThat(messages(new SysSocialBo(), OnUpdate.class)).contains("主键不能为空", "用户的 ID不能为空");
    }

    @Test
    @DisplayName("业务模块登记的菜单：校验提示")
    void remoteMenuBo() {
        assertThat(messages(new RemoteMenuBo())).containsExactlyInAnyOrder("菜单 ID 不能为空", "上级菜单 ID 不能为空",
            "菜单名称不能为空", "菜单类型不能为空");
        RemoteMenuBo bo = new RemoteMenuBo();
        bo.setMenuId(1L);
        bo.setParentId(0L);
        bo.setMenuName("m");
        bo.setMenuType("X");
        bo.setVisible("2");
        assertThat(messages(bo)).containsExactlyInAnyOrder("菜单类型只能是 M、C、F", "显示状态只能是 0 或 1");
    }

    @Test
    @DisplayName("套餐请求体：新增、修改时名称与菜单必填，修改时编号必填")
    void tenantPackageBo() {
        assertThat(messages(new SysTenantPackageBo(), OnCreate.class)).containsExactlyInAnyOrder("套餐名称不能为空", "套餐菜单不能为空");
        assertThat(messages(new SysTenantPackageBo(), OnUpdate.class))
            .containsExactlyInAnyOrder("套餐编号不能为空", "套餐名称不能为空", "套餐菜单不能为空");
    }
}
