-- 校园社团活动审批系统（第二步：社团数据模型 + 两级审批 + 6 种状态）
-- MySQL 8.0+
-- 执行方式（CMD）：mysql -u root -p < db\schema.sql
-- 注意：本脚本会 DROP TABLE 并重建，已有数据请改用 db\upgrade-02-clubs.sql

CREATE DATABASE IF NOT EXISTS campus_club
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE campus_club;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS message;
DROP TABLE IF EXISTS application_history;
DROP TABLE IF EXISTS objection;
DROP TABLE IF EXISTS application;
DROP TABLE IF EXISTS club;
DROP TABLE IF EXISTS `user`;
SET FOREIGN_KEY_CHECKS = 1;

-- 用户表：club_id 先建列，等 club 表建好后补外键
CREATE TABLE `user` (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  username    VARCHAR(50)  NOT NULL,
  password    VARCHAR(100) NOT NULL COMMENT '演示项目明文存储，生产环境必须加密',
  real_name   VARCHAR(50)  NOT NULL,
  role        VARCHAR(20)  NOT NULL COMMENT 'STUDENT / CLUB_LEADER / TEACHER / ADMIN',
  club_id     BIGINT       DEFAULT NULL COMMENT '所属社团；团委老师和管理员为空',
  enabled     TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  KEY idx_user_club (club_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

-- 社团表
CREATE TABLE club (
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

-- user 和 club 互相引用，两张表都建好以后再补 user 的外键
ALTER TABLE `user`
  ADD CONSTRAINT fk_user_club FOREIGN KEY (club_id) REFERENCES club (id);

-- 申请表：6 种状态
CREATE TABLE application (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  student_id     BIGINT       NOT NULL,
  club_id        BIGINT       NOT NULL,
  activity_name  VARCHAR(100) NOT NULL,
  location       VARCHAR(100) NOT NULL,
  budget         DECIMAL(10,2) DEFAULT NULL COMMENT '活动预算（元）',
  reason         VARCHAR(500) DEFAULT NULL COMMENT '申请理由',
  attachment_path VARCHAR(255) DEFAULT NULL COMMENT '附件相对路径',
  reminded       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否已发超时催办',
  escalated      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否已超时升级',
  escalated_at   DATETIME     DEFAULT NULL COMMENT '升级时间',
  status         TINYINT      NOT NULL DEFAULT 0
                 COMMENT '0待社团初审 1待团委审批 2已通过 3社团退回 4团委驳回 5已撤回',
  reject_reason  VARCHAR(255) DEFAULT NULL,
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_application_student (student_id),
  KEY idx_application_club (club_id),
  KEY idx_application_status (status),
  CONSTRAINT fk_application_student FOREIGN KEY (student_id) REFERENCES `user` (id),
  CONSTRAINT fk_application_club FOREIGN KEY (club_id) REFERENCES club (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '社团活动申请表';

-- 公示异议：只针对已通过（status = 2）的申请
CREATE TABLE objection (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  application_id  BIGINT       NOT NULL,
  submitter_id    BIGINT       DEFAULT NULL,
  submitter_name  VARCHAR(50)  DEFAULT NULL COMMENT '提交人姓名快照',
  reason          VARCHAR(255) NOT NULL,
  status          TINYINT      NOT NULL DEFAULT 0 COMMENT '0待处理 1成立 2不成立',
  handle_note     VARCHAR(255) DEFAULT NULL,
  handler_id      BIGINT       DEFAULT NULL,
  handled_at      DATETIME     DEFAULT NULL,
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_objection_application (application_id),
  KEY idx_objection_status (status),
  CONSTRAINT fk_objection_application FOREIGN KEY (application_id) REFERENCES application (id),
  CONSTRAINT fk_objection_submitter FOREIGN KEY (submitter_id) REFERENCES `user` (id),
  CONSTRAINT fk_objection_handler FOREIGN KEY (handler_id) REFERENCES `user` (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '公示异议表';

-- 申请历史留痕：每次提交/修改/撤回/审批/异议打回都记一条
CREATE TABLE application_history (
  id              BIGINT      NOT NULL AUTO_INCREMENT,
  application_id  BIGINT      NOT NULL,
  action          VARCHAR(30) NOT NULL
                  COMMENT 'SUBMIT/RESUBMIT/WITHDRAW/CLUB_APPROVE/CLUB_REJECT/TEACHER_APPROVE/TEACHER_REJECT/OBJECTION_ACCEPT',
  from_status     TINYINT     DEFAULT NULL,
  to_status       TINYINT     NOT NULL,
  operator_id     BIGINT      DEFAULT NULL,
  operator_name   VARCHAR(50) DEFAULT NULL COMMENT '操作人姓名快照',
  operator_role   VARCHAR(20) DEFAULT NULL,
  note            VARCHAR(255) DEFAULT NULL,
  created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_history_application (application_id),
  CONSTRAINT fk_history_application FOREIGN KEY (application_id) REFERENCES application (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '申请历史留痕表';

-- 站内消息：学生提交 / 社长初审 / 审批结果时自动生成
CREATE TABLE message (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  user_id     BIGINT       NOT NULL COMMENT '接收人 user.id',
  content     VARCHAR(500) NOT NULL COMMENT '消息内容',
  is_read     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '0 未读，1 已读',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_message_user (user_id),
  KEY idx_message_unread (user_id, is_read),
  CONSTRAINT fk_message_user FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '站内消息表';

-- 测试账号（密码均为 123456），四种角色
INSERT INTO `user` (id, username, password, real_name, role) VALUES
  (1, 'zhangsan',     '123456', '张三',       'STUDENT'),
  (2, 'lisi',         '123456', '李四',       'STUDENT'),
  (3, 'teacher',      '123456', '李老师',     'TEACHER'),
  (4, 'club_leader',  '123456', '王社长',     'CLUB_LEADER'),
  (5, 'club_leader2', '123456', '赵社长',     'CLUB_LEADER'),
  (6, 'admin',        '123456', '系统管理员', 'ADMIN');

-- 两个社团，负责人分别对应上面的两个 CLUB_LEADER
INSERT INTO club (id, name, description, leader_id) VALUES
  (1, '摄影协会', '校园摄影、外拍与展览活动', 4),
  (2, '篮球社',   '校内篮球赛事与训练营',     5);

-- 学生和负责人归属社团；团委老师、管理员不绑定社团
UPDATE `user` SET club_id = 1 WHERE username IN ('zhangsan', 'club_leader');
UPDATE `user` SET club_id = 2 WHERE username IN ('lisi', 'club_leader2');

-- 六种状态各准备一条，登录后可以直接看到效果
INSERT INTO application
  (id, student_id, club_id, activity_name, location, status, reject_reason, created_at, updated_at)
VALUES
  (1, 1, 1, '校园摄影展',     '图书馆前广场', 0, NULL, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY),
  (2, 1, 1, '旧物漂流活动',   '大学生活动中心', 2, NULL, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 3 DAY),
  (3, 1, 1, '夜间荧光跑',     '校园环道',     4, '活动规模过大，请缩小规模后重新申请。', NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 5 DAY),
  (4, 2, 2, '新生篮球友谊赛', '南区篮球场',   0, NULL, NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 2 HOUR),
  (5, 1, 1, '校园舞蹈大赛',   '学校礼堂',     1, NULL, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 1 DAY),
  (6, 2, 2, '3V3 篮球挑战赛', '北区篮球场',   3, '场地冲突，请改到北区篮球场并避开周三下午。', NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 2 DAY),
  (7, 1, 1, '社团纳新快闪',   '中心广场',     5, NULL, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 4 DAY);

-- 一条待处理的演示异议：李四对「旧物漂流活动」提出异议
INSERT INTO objection (application_id, submitter_id, submitter_name, reason, status)
VALUES (2, 2, '李四', '该活动场地与篮球社训练时间冲突，请核实场地安排。', 0);
