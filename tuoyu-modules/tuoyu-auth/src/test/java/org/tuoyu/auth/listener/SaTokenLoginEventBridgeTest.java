package org.tuoyu.auth.listener;

import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.tuoyu.auth.event.UserLoginSuccessEvent;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@DisplayName("Sa-Token 登录事件转为 Spring 事件（只处理后台默认域）")
class SaTokenLoginEventBridgeTest {

    @Test
    @DisplayName("后台默认域（login）的登录发布带登录 ID、令牌与登录参数的事件")
    void publishesLoginSuccess() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        SaLoginParameter parameter = new SaLoginParameter();

        new SaTokenLoginEventBridge(publisher).doLogin("login", "sys_user-1", "token", parameter);

        verify(publisher).publishEvent(new UserLoginSuccessEvent("sys_user-1", "token", parameter));
    }

    @Test
    @DisplayName("其他登录域的登录不发布事件：后台的在线记录、登录日志与最近登录信息不受影响")
    void otherDomainLoginsAreIgnored() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        new SaTokenLoginEventBridge(publisher).doLogin("sample-member", "member-1", "token", new SaLoginParameter());

        verify(publisher, never()).publishEvent(any(UserLoginSuccessEvent.class));
    }

}
