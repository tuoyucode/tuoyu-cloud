package org.tuoyu.workflow.service.impl;

import cn.hutool.core.convert.Convert;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.tuoyu.common.translation.annotation.TranslationType;
import org.tuoyu.common.translation.core.TranslationInterface;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.common.constant.FlowConstant;
import org.tuoyu.workflow.service.IFlwCategoryService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 流程分类名称翻译实现：分类 ID（或逗号分隔的多个 ID）翻译为分类名称
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@RequiredArgsConstructor
@TranslationType(type = FlowConstant.CATEGORY_ID_TO_NAME)
@Service
public class CategoryNameTranslationImpl implements TranslationInterface<String> {

    private final IFlwCategoryService categoryService;

    /**
     * 将分类 ID 翻译为分类名称
     *
     * @param key   分类 ID
     * @param other 额外参数
     * @return 分类名称
     */
    @Override
    public String translation(Object key, String other) {
        if (key == null) {
            return null;
        }
        return categoryService.selectCategoryNameById(Convert.toLong(key));
    }

    /**
     * 批量将分类 ID 翻译为分类名称
     *
     * @param keys  分类 ID 集合
     * @param other 额外参数
     * @return 原始键与分类名称的映射
     */
    @Override
    public Map<Object, String> translationBatch(Set<Object> keys, String other) {
        Set<Long> categoryIds = collectLongIds(keys);
        if (categoryIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> names = categoryService.selectCategoryNameByIds(categoryIds);
        Map<Object, String> result = new LinkedHashMap<>(keys.size());
        for (Object key : keys) {
            result.put(key, buildValue(key, names));
        }
        return result;
    }

    /**
     * 根据原始键构建翻译值
     */
    private String buildValue(Object source, Map<Long, String> names) {
        if (source instanceof String ids) {
            return joinMappedValues(ids, names::get);
        }
        return source == null ? null : names.get(Convert.toLong(source));
    }

}
