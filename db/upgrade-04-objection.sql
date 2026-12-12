-- 第三步第二小步：公示与异议
-- 只新增 objection 表，不改动已有表和已有数据。
-- 执行（CMD）：mysql -u root -p < db\upgrade-04-objection.sql
-- 本脚本可重复执行（CREATE TABLE IF NOT EXISTS，不会覆盖已存在的异议数据）。

USE campus_club;

CREATE TABLE IF NOT EXISTS objection (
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

-- 核对：表结构
SHOW COLUMNS FROM objection;
