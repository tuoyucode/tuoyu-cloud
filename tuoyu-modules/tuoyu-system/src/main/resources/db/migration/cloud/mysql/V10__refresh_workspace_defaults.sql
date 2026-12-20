-- 工作空间初始化数据。固定种子 ID 与原始值共同匹配，自定义名称、联系方式和权限配置不覆盖。
-- 组织层级、主键及用户关联保持稳定；岗位、角色的新编码已被占用时保留该条记录。

update sys_dept set dept_name = 'tuoyu 工作空间'
where tenant_id = 'default' and dept_id = 1761000000000000100 and dept_name = 'XXX科技';
update sys_dept set dept_name = '平台服务中心'
where tenant_id = 'default' and dept_id = 1761000000000000101 and dept_name = '深圳总公司';
update sys_dept set dept_name = '应用交付中心'
where tenant_id = 'default' and dept_id = 1761000000000000102 and dept_name = '长沙分公司';
update sys_dept set dept_name = '应用研发组'
where tenant_id = 'default' and dept_id = 1761000000000000103 and dept_name = '研发部门';
update sys_dept set dept_name = '产品体验组'
where tenant_id = 'default' and dept_id = 1761000000000000104 and dept_name = '市场部门';
update sys_dept set dept_name = '质量保障组'
where tenant_id = 'default' and dept_id = 1761000000000000105 and dept_name = '测试部门';
update sys_dept set dept_name = '资源协同组'
where tenant_id = 'default' and dept_id = 1761000000000000106 and dept_name = '财务部门';
update sys_dept set dept_name = '运行保障组'
where tenant_id = 'default' and dept_id = 1761000000000000107 and dept_name = '运维部门';
update sys_dept set dept_name = '项目实施组'
where tenant_id = 'default' and dept_id = 1761000000000000108 and dept_name = '市场部门';
update sys_dept set dept_name = '客户支持组'
where tenant_id = 'default' and dept_id = 1761000000000000109 and dept_name = '财务部门';

update sys_dept set phone = null
where tenant_id = 'default' and dept_id between 1761000000000000100 and 1761000000000000109
  and phone = '15888888888';
update sys_dept set email = null
where tenant_id = 'default' and dept_id between 1761000000000000100 and 1761000000000000109
  and email = 'xxx@qq.com';
update sys_user set phone_number = ''
where tenant_id = 'default' and user_id = 1761100000000000001 and user_name = 'admin'
  and phone_number = '15888888888';

-- DISTINCT 派生表检查名称与编码占用，避免与已有自定义记录冲突。
update sys_post set post_code = 'platform_ops', post_name = '平台运维',
  post_category = coalesce(post_category, 'platform')
where tenant_id = 'default' and post_id = 1761200000000000001 and post_code = 'ceo' and post_name = '董事长'
  and not exists (select 1 from (select distinct tenant_id, post_code, post_name from sys_post) occupied
    where occupied.tenant_id = 'default' and (occupied.post_code = 'platform_ops' or occupied.post_name = '平台运维'));
update sys_post set post_code = 'application_dev', post_name = '应用开发',
  post_category = coalesce(post_category, 'application')
where tenant_id = 'default' and post_id = 1761200000000000002 and post_code = 'se' and post_name = '项目经理'
  and not exists (select 1 from (select distinct tenant_id, post_code, post_name from sys_post) occupied
    where occupied.tenant_id = 'default' and (occupied.post_code = 'application_dev' or occupied.post_name = '应用开发'));
update sys_post set post_code = 'service_support', post_name = '服务支持',
  post_category = coalesce(post_category, 'service')
where tenant_id = 'default' and post_id = 1761200000000000003 and post_code = 'hr' and post_name = '人力资源'
  and not exists (select 1 from (select distinct tenant_id, post_code, post_name from sys_post) occupied
    where occupied.tenant_id = 'default' and (occupied.post_code = 'service_support' or occupied.post_name = '服务支持'));
update sys_post set post_code = 'workspace_member', post_name = '协作成员',
  post_category = coalesce(post_category, 'collaboration')
where tenant_id = 'default' and post_id = 1761200000000000004 and post_code = 'user' and post_name = '普通员工'
  and not exists (select 1 from (select distinct tenant_id, post_code, post_name from sys_post) occupied
    where occupied.tenant_id = 'default' and (occupied.post_code = 'workspace_member' or occupied.post_name = '协作成员'));

update sys_role set role_key = 'workspace_lead', role_name = '团队负责人'
where tenant_id = 'default' and role_id = 1761300000000000003
  and role_key = 'test1' and role_name = '本部门及以下' and data_scope = '4'
  and not exists (select 1 from (select distinct tenant_id, role_key, role_name from sys_role) occupied
    where occupied.tenant_id = 'default' and (occupied.role_key = 'workspace_lead' or occupied.role_name = '团队负责人'));
update sys_role set role_key = 'workspace_member', role_name = '协作成员'
where tenant_id = 'default' and role_id = 1761300000000000004
  and role_key = 'test2' and role_name = '仅本人' and data_scope = '5'
  and not exists (select 1 from (select distinct tenant_id, role_key, role_name from sys_role) occupied
    where occupied.tenant_id = 'default' and (occupied.role_key = 'workspace_member' or occupied.role_name = '协作成员'));

update sys_notice set notice_title = '欢迎使用 tuoyu 工作空间',
  notice_content = '从组织管理开始配置工作空间，按职责设置岗位与角色，再为成员分配所需权限。示例组织可按实际团队调整。'
where tenant_id = 'default' and notice_id = 1761800000000000001
  and notice_title = '温馨提醒：2018-07-01 新版本发布啦' and notice_content = '新版本内容';
update sys_notice set notice_title = '账号与权限配置指引',
  notice_content = '上线前请核对管理员联系方式、角色授权与数据范围。日常操作使用独立成员账号，并定期检查登录日志和操作日志。'
where tenant_id = 'default' and notice_id = 1761800000000000002
  and notice_title = '维护通知：2018-07-01 系统凌晨维护' and notice_content = '维护内容';
