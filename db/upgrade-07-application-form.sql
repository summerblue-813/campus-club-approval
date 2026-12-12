-- 第八步：申请表补全 + 附件
-- 只给 application 表加三列，不改动已有数据；老数据这三列为 NULL。
-- 执行（CMD）：mysql -u root -p < db\upgrade-07-application-form.sql
-- 本脚本只能执行一次，重复执行会报 Duplicate column name 并中止。

USE campus_club;

ALTER TABLE application
  ADD COLUMN budget DECIMAL(10,2) DEFAULT NULL COMMENT '活动预算（元）' AFTER location,
  ADD COLUMN reason VARCHAR(500) DEFAULT NULL COMMENT '申请理由' AFTER budget,
  ADD COLUMN attachment_path VARCHAR(255) DEFAULT NULL COMMENT '附件相对路径' AFTER reason;

-- 核对：新列已存在
SELECT id, activity_name, budget, reason, attachment_path FROM application ORDER BY id LIMIT 5;
