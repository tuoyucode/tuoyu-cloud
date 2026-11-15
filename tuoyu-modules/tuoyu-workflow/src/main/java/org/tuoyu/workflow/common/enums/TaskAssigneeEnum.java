package org.tuoyu.workflow.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;

import java.util.Arrays;
import java.util.List;

/**
 * 流程办理人类型：设计器选择办理人的页签，也是节点办理人存储标识的前缀
 *
 * @author tuoyu
 */
@Getter
@AllArgsConstructor
public enum TaskAssigneeEnum {

    /**
     * 用户，存储标识为用户 ID 本身，没有前缀
     */
    USER("用户", ""),

    /**
     * 角色，存储标识形如 role:角色ID
     */
    ROLE("角色", "role:"),

    /**
     * 部门，存储标识形如 dept:部门ID
     */
    DEPT("部门", "dept:"),

    /**
     * 岗位，存储标识形如 post:岗位ID
     */
    POST("岗位", "post:"),

    /**
     * SpEL 表达式，整串就是表达式
     */
    SPEL("SpEL表达式", "");

    /**
     * 类型名称，也是设计器的页签名
     */
    private final String desc;

    /**
     * 存储标识前缀，用户与表达式没有前缀
     */
    private final String code;

    /**
     * 按页签名称查找类型
     *
     * @param desc 类型名称
     * @return 对应的类型
     * @throws ServiceException 没有该名称时
     */
    public static TaskAssigneeEnum fromDesc(String desc) {
        return Arrays.stream(values()).filter(type -> type.getDesc().equals(desc)).findFirst()
            .orElseThrow(() -> new ServiceException("未知的办理人类型: " + desc));
    }

    /**
     * 按存储标识前缀查找类型（空前缀为用户）
     *
     * @param code 存储标识前缀
     * @return 对应的类型
     * @throws ServiceException 没有该前缀时
     */
    public static TaskAssigneeEnum fromCode(String code) {
        return Arrays.stream(values()).filter(type -> type.getCode().equals(code)).findFirst()
            .orElseThrow(() -> new ServiceException("未知的办理人类型代码: " + code));
    }

    /**
     * @return 全部类型的页签名称（声明顺序），设计器的类型下拉
     */
    public static List<String> getAssigneeTypeList() {
        return Arrays.stream(values()).map(TaskAssigneeEnum::getDesc).toList();
    }

    /**
     * @return 选择该类型时是否需要同时提供部门树（用户、部门、岗位按部门归类）
     */
    public boolean needsDeptService() {
        return this == USER || this == DEPT || this == POST;
    }

    /**
     * 存储标识是否为表达式（以 {@code $} 或 {@code #} 开头，交给流程表达式求值）
     *
     * @param value 存储标识
     * @return true 表示是表达式
     */
    public static boolean isSpelExpression(String value) {
        return StringUtils.isNotEmpty(value) && (value.startsWith("$") || value.startsWith("#"));
    }

}
