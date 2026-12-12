-- 第二步：社团数据模型 + 6 种审批状态 + 社团负责人初审
-- 适用：已经跑过第一步（4 角色）的库，保留现有申请数据。
-- 执行（CMD）：mysql -u root -p < db\upgrade-02-clubs.sql
--
-- 本脚本只能执行一次：状态码 1/2 会被重新映射成 2/4，重复执行会把数据改坏。
-- 重复执行会在 `ALTER TABLE user ADD COLUMN club_id` 处报 column exists 并中止，
-- 此时数据库没有被二次修改，属正常现象。

USE campus_club;

-- 1. 补一个篮球社负责人账号，方便验证「每个负责人只看本社团」
INSERT INTO `user` (username, password, real_name, role)
VALUES ('club_leader2', '123456', '赵社长', 'CLUB_LEADER')
ON DUPLICATE KEY UPDATE real_name = '赵社长', role = 'CLUB_LEADER';

-- 2. 社团表
CREATE TABLE IF NOT EXISTS club (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(50)  NOT NULL,
  description VARCHAR(255) DEFAULT NULL,
  leader_id   BIGINT       DEFAULT NULL COMMENT '社团负责人 user.id',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_club_name (name),
  KEY idx_club_leader (leader_id),
  CONSTRAINT fk_club_leader FOREIGN KEY (leader_id) REFERENCES `user` (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '社团表';

-- 3. 用户表加所属社团
ALTER TABLE `user`
  ADD COLUMN club_id BIGINT DEFAULT NULL COMMENT '所属社团；团委老师和管理员为空' AFTER role;
ALTER TABLE `user` ADD KEY idx_user_club (club_id);
ALTER TABLE `user`
  ADD CONSTRAINT fk_user_club FOREIGN KEY (club_id) REFERENCES club (id);

-- 4. 两个种子社团（负责人用用户名反查，兼容不同自增 id）
INSERT INTO club (name, description) VALUES
  ('摄影协会', '校园摄影、外拍与展览活动'),
  ('篮球社',   '校内篮球赛事与训练营');

UPDATE club SET leader_id = (SELECT id FROM `user` WHERE username = 'club_leader')
WHERE name = '摄影协会';
UPDATE club SET leader_id = (SELECT id FROM `user` WHERE username = 'club_leader2')
WHERE name = '篮球社';

-- 5. 学生和负责人绑定社团；团委老师、管理员保持为空
UPDATE `user` SET club_id = (SELECT id FROM club WHERE name = '摄影协会')
WHERE username IN ('zhangsan', 'club_leader');
UPDATE `user` SET club_id = (SELECT id FROM club WHERE name = '篮球社')
WHERE username IN ('lisi', 'club_leader2');

-- 6. 申请表加社团，用提交人所属社团回填
ALTER TABLE application ADD COLUMN club_id BIGINT DEFAULT NULL AFTER student_id;
UPDATE application a
  JOIN `user` u ON u.id = a.student_id
SET a.club_id = u.club_id
WHERE a.club_id IS NULL;

ALTER TABLE application MODIFY COLUMN club_id BIGINT NOT NULL;
ALTER TABLE application ADD KEY idx_application_club (club_id);
ALTER TABLE application
  ADD CONSTRAINT fk_application_club FOREIGN KEY (club_id) REFERENCES club (id);

-- 7. 状态码从 3 种映射到 6 种（只做一次！）
--    旧 0 待初审   -> 新 0 待社团初审
--    旧 1 已通过   -> 新 2 已通过
--    旧 2 已驳回   -> 新 4 团委驳回（旧版只有团委一级审批）
UPDATE application
SET status = CASE status
               WHEN 0 THEN 0
               WHEN 1 THEN 2
               WHEN 2 THEN 4
               ELSE status
             END
WHERE status IN (0, 1, 2);

ALTER TABLE application
  MODIFY COLUMN status TINYINT NOT NULL DEFAULT 0
  COMMENT '0待社团初审 1待团委审批 2已通过 3社团退回 4团委驳回 5已撤回';

-- 8. 核对结果
SELECT id, username, real_name, role, club_id FROM `user` ORDER BY id;
SELECT id, student_id, club_id, activity_name, status FROM application ORDER BY id;
