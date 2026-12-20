-- 默认工作空间的展示名称。仅匹配固定种子记录与默认文案，保留自定义内容。
update sys_dept set dept_name = '拓宇工作空间'
where tenant_id = 'default' and dept_id = 1761000000000000100
  and dept_name = 'tuoyu 工作空间';

update sys_notice set notice_title = '欢迎使用拓宇工作空间'
where tenant_id = 'default' and notice_id = 1761800000000000001
  and notice_title = '欢迎使用 tuoyu 工作空间'
  and notice_content = '从组织管理开始配置工作空间，按职责设置岗位与角色，再为成员分配所需权限。示例组织可按实际团队调整。';
