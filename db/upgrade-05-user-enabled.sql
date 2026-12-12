-- 第四步 A：管理员用户管理所需的账号启停字段
-- 只给 user 表加一列 enabled，不动其它表和数据。
-- 执行（CMD）：mysql -u root -p < db\upgrade-05-user-enabled.sql
--
-- 本脚本只能执行一次；重复执行会在 ADD COLUMN 处报 Duplicate column name 并中止，
-- 已有数据不会被二次修改，属正常现象。

USE campus_club;

ALTER TABLE `user`
  ADD COLUMN enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '1启用 0停用' AFTER club_id;

-- 核对：所有历史账号默认都是启用状态
SELECT id, username, real_name, role, club_id, enabled FROM `user` ORDER BY id;
