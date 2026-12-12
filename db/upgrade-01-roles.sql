-- 角色升级第一步：从 2 种角色扩到 4 种
-- 只改 user.role 的注释和测试账号，不动 application 表、不改审批流。
-- 适用：已经跑过旧版 db/schema.sql，不想清空数据的库。
-- 执行（CMD）：mysql -u root -p < db\upgrade-01-roles.sql
-- 本脚本可重复执行。

USE campus_club;

-- 1. 更新角色列注释。VARCHAR(20) 足够存 CLUB_LEADER，无需改类型和长度。
ALTER TABLE `user`
  MODIFY COLUMN role VARCHAR(20) NOT NULL
  COMMENT 'STUDENT 学生 / CLUB_LEADER 社团负责人 / TEACHER 团委老师 / ADMIN 管理员';

-- 2. 补齐四种角色的测试账号（密码 123456）
--    已存在的账号只修正姓名和角色，不覆盖密码，也不影响已有申请数据。
INSERT INTO `user` (username, password, real_name, role)
VALUES ('zhangsan', '123456', '张三', 'STUDENT')
ON DUPLICATE KEY UPDATE real_name = '张三', role = 'STUDENT';

INSERT INTO `user` (username, password, real_name, role)
VALUES ('lisi', '123456', '李四', 'STUDENT')
ON DUPLICATE KEY UPDATE real_name = '李四', role = 'STUDENT';

INSERT INTO `user` (username, password, real_name, role)
VALUES ('teacher', '123456', '李老师', 'TEACHER')
ON DUPLICATE KEY UPDATE real_name = '李老师', role = 'TEACHER';

INSERT INTO `user` (username, password, real_name, role)
VALUES ('club_leader', '123456', '王社长', 'CLUB_LEADER')
ON DUPLICATE KEY UPDATE real_name = '王社长', role = 'CLUB_LEADER';

INSERT INTO `user` (username, password, real_name, role)
VALUES ('admin', '123456', '系统管理员', 'ADMIN')
ON DUPLICATE KEY UPDATE real_name = '系统管理员', role = 'ADMIN';

-- 3. 核对结果：应该能看到 4 种角色
SELECT id, username, real_name, role FROM `user` ORDER BY id;
