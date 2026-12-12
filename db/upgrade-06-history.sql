-- 第五步 A：申请历史留痕
-- 只新增 application_history 表，不改动已有表和已有数据。
-- 执行（CMD）：mysql -u root -p < db\upgrade-06-history.sql
-- 本脚本可重复执行（CREATE TABLE IF NOT EXISTS）。

USE campus_club;

CREATE TABLE IF NOT EXISTS application_history (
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

-- 核对：表结构
SHOW COLUMNS FROM application_history;
