-- 第十步：超时提醒与升级
-- 给 application 加三列：是否已发催办、是否已升级、升级时间。
-- 执行（CMD）：mysql -u root -p < db\upgrade-09-timeout.sql
-- 本脚本只能执行一次，重复执行会报 Duplicate column name 并中止。

USE campus_club;

ALTER TABLE application
  ADD COLUMN reminded TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已发超时催办' AFTER attachment_path,
  ADD COLUMN escalated TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已超时升级' AFTER reminded,
  ADD COLUMN escalated_at DATETIME DEFAULT NULL COMMENT '升级时间' AFTER escalated;

-- 核对
SELECT id, activity_name, status, updated_at, reminded, escalated, escalated_at
FROM application ORDER BY id LIMIT 5;
