-- 第九步：消息通知
-- 只新增 message 表，不改动已有表和已有数据。
-- 执行（CMD）：mysql -u root -p < db\upgrade-08-message.sql
-- 本脚本可重复执行（CREATE TABLE IF NOT EXISTS）。

USE campus_club;

CREATE TABLE IF NOT EXISTS message (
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

-- 核对：表结构
SHOW COLUMNS FROM message;
