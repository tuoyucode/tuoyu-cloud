package org.tuoyu.workflow.handler;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.exception.FlowException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.tuoyu.common.core.domain.ApiResult;
import org.tuoyu.common.core.web.ApiErrors;
import org.tuoyu.common.core.web.ExceptionHandlerOrder;

/**
 * 流程引擎异常：引擎拒绝的操作（流程已结束、节点不存在、表达式不允许等）是业务失败，按 400 返回引擎的提示，
 * 不当作服务端错误记录堆栈
 *
 * @author tuoyu
 */
@Slf4j
@Order(ExceptionHandlerOrder.MODULE)
@RestControllerAdvice
public class FlowExceptionHandler {

    /**
     * @param e       流程引擎异常
     * @param request 当前请求
     * @return 400 与引擎的提示信息
     */
    @ExceptionHandler(FlowException.class)
    public ResponseEntity<ApiResult<Void>> handleFlowException(FlowException e, HttpServletRequest request) {
        log.warn("流程引擎拒绝操作 [{}]: {}", request.getRequestURI(), e.getMessage());
        return ApiErrors.response(HttpStatus.BAD_REQUEST.value(), e.getMessage());
    }

}
