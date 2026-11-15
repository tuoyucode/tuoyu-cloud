package org.tuoyu.workflow.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.warm.flow.core.dto.DefJson;
import org.dromara.warm.flow.core.entity.Definition;
import org.dromara.warm.flow.core.enums.NodeType;
import org.dromara.warm.flow.core.enums.PublishStatus;
import org.dromara.warm.flow.core.service.DefService;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.dromara.warm.flow.orm.entity.FlowHisTask;
import org.dromara.warm.flow.orm.entity.FlowNode;
import org.dromara.warm.flow.orm.mapper.FlowDefinitionMapper;
import org.dromara.warm.flow.orm.mapper.FlowHisTaskMapper;
import org.dromara.warm.flow.orm.mapper.FlowNodeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.tuoyu.common.core.domain.PageResult;
import org.tuoyu.common.core.exception.ServiceException;
import org.tuoyu.common.core.utils.StringUtils;
import org.tuoyu.common.core.utils.StreamUtils;
import org.tuoyu.common.json.utils.JsonUtils;
import org.tuoyu.common.mybatis.core.page.PageParam;
import org.tuoyu.common.mybatis.core.query.LambdaQueryBuilder;
import org.tuoyu.common.mybatis.core.query.QueryBuilder;
import org.tuoyu.workflow.common.ConditionalOnEnable;
import org.tuoyu.workflow.domain.vo.FlowDefinitionVo;
import org.tuoyu.workflow.mapper.FlwCategoryMapper;
import org.tuoyu.workflow.service.IFlwCommonService;
import org.tuoyu.workflow.service.IFlwDefinitionService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * 流程定义 服务层实现。发布前校验每个中间节点（申请人节点除外）都配置了办理人，
 * 未配置的节点直接列出让设计者补全
 *
 * @author tuoyu
 */
@ConditionalOnEnable
@Slf4j
@RequiredArgsConstructor
@Service
public class FlwDefinitionServiceImpl implements IFlwDefinitionService {

    private final DefService defService;
    private final FlowDefinitionMapper flowDefinitionMapper;
    private final FlowHisTaskMapper flowHisTaskMapper;
    private final FlowNodeMapper flowNodeMapper;
    private final FlwCategoryMapper flwCategoryMapper;
    private final IFlwCommonService flwCommonService;

    @Override
    public PageResult<FlowDefinitionVo> queryList(FlowDefinition flowDefinition, PageParam pageParam) {
        return toPageResult(flowDefinitionMapper.selectPage(pageParam.toPage(FlowDefinition.class),
            listQuery(flowDefinition)
                .eq(FlowDefinition::getIsPublish, PublishStatus.PUBLISHED.getKey())
                .build()));
    }

    @Override
    public PageResult<FlowDefinitionVo> unPublishList(FlowDefinition flowDefinition, PageParam pageParam) {
        return toPageResult(flowDefinitionMapper.selectPage(pageParam.toPage(FlowDefinition.class),
            listQuery(flowDefinition)
                .in(FlowDefinition::getIsPublish,
                    List.of(PublishStatus.UNPUBLISHED.getKey(), PublishStatus.EXPIRED.getKey()))
                .build()));
    }

    @Override
    public Definition getById(Long id) {
        return defService.getById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void insertDefinition(FlowDefinition flowDefinition) {
        if (!defService.checkAndSave(flowDefinition)) {
            throw new ServiceException("新增流程定义失败");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateDefinition(FlowDefinition flowDefinition) {
        if (!defService.updateById(flowDefinition)) {
            throw new ServiceException("流程定义不存在，无法修改");
        }
    }

    /**
     * 发布：中间节点（申请人节点除外）都要配置办理人
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void publish(Long id) {
        List<FlowNode> nodes = flowNodeMapper.selectList(QueryBuilder.lambda(FlowNode.class)
            .eq(FlowNode::getDefinitionId, id)
            .build());
        if (!nodes.isEmpty()) {
            String applyNodeCode = flwCommonService.applyNodeCode(id);
            List<String> missingHandlers = nodes.stream()
                .filter(node -> NodeType.BETWEEN.getKey().equals(node.getNodeType()))
                .filter(node -> !Objects.equals(node.getNodeCode(), applyNodeCode))
                .filter(node -> StringUtils.isBlank(node.getPermissionFlag()))
                .map(FlowNode::getNodeName)
                .toList();
            if (!missingHandlers.isEmpty()) {
                throw new ServiceException("节点【{}】未配置办理人!", String.join(",", missingHandlers));
            }
        }
        if (!defService.publish(id)) {
            throw new ServiceException("发布流程定义失败，流程定义未更新");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void unPublish(Long id) {
        if (!defService.unPublish(id)) {
            throw new ServiceException("取消发布流程定义失败，流程定义未更新");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void copyDef(Long id) {
        if (!defService.copyDef(id)) {
            throw new ServiceException("复制流程定义失败");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void active(Long id, boolean active) {
        boolean updated = active ? defService.active(id) : defService.unActive(id);
        if (!updated) {
            throw new ServiceException((active ? "激活" : "挂起") + "流程定义失败，流程定义未更新");
        }
    }

    @Override
    public String exportJson(Long id) {
        return defService.exportJson(id);
    }

    @Override
    public void exportDef(Long id, HttpServletResponse response) throws IOException {
        byte[] content = exportJson(id).getBytes(StandardCharsets.UTF_8);
        response.reset();
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/text");
        response.setHeader("Content-Disposition", "attachment;");
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void importJson(MultipartFile file, String category) {
        DefJson defJson;
        try {
            defJson = JsonUtils.parseObject(file.getBytes(), DefJson.class);
        } catch (IOException e) {
            throw new IllegalStateException("文件读取失败，请检查文件内容", e);
        }
        defJson.setCategory(category);
        defService.importDef(defJson);
    }

    /**
     * 删除：被流程实例使用过（有历史任务）的定义不能删除
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void removeDef(List<Long> ids) {
        List<Long> usedDefinitionIds = flowHisTaskMapper.selectList(QueryBuilder.lambda(FlowHisTask.class)
                .in(FlowHisTask::getDefinitionId, ids)
                .build())
            .stream().map(FlowHisTask::getDefinitionId).filter(Objects::nonNull).distinct().toList();
        if (!usedDefinitionIds.isEmpty()) {
            List<String> usedFlowCodes = flowDefinitionMapper.selectByIds(usedDefinitionIds).stream()
                .map(FlowDefinition::getFlowCode)
                .toList();
            if (!usedFlowCodes.isEmpty()) {
                throw new ServiceException("流程定义【" + String.join(",", usedFlowCodes) + "】已被使用不可被删除！");
            }
        }
        try {
            defService.removeDef(ids);
        } catch (Exception e) {
            log.error("删除流程定义 {} 失败", ids, e);
            throw new RuntimeException("Failed to remove flow definitions", e);
        }
    }

    /**
     * 流程定义列表与统计共用的查询条件：按分类筛选时包含全部下级分类
     */
    private LambdaQueryBuilder<FlowDefinition> listQuery(FlowDefinition flowDefinition) {
        LambdaQueryBuilder<FlowDefinition> query = QueryBuilder.lambda(FlowDefinition.class)
            .likeIfText(FlowDefinition::getFlowCode, flowDefinition.getFlowCode())
            .likeIfText(FlowDefinition::getFlowName, flowDefinition.getFlowName());
        if (StringUtils.isNotBlank(flowDefinition.getCategory())) {
            List<Long> categoryIds = flwCategoryMapper.selectCategoryIdsByParentId(Convert.toLong(flowDefinition.getCategory()));
            query.in(FlowDefinition::getCategory, StreamUtils.toList(categoryIds, Convert::toStr));
        }
        return query.orderByDesc(FlowDefinition::getCreateTime);
    }

    private static PageResult<FlowDefinitionVo> toPageResult(Page<FlowDefinition> page) {
        return PageResult.of(BeanUtil.copyToList(page.getRecords(), FlowDefinitionVo.class), page.getTotal());
    }

}
