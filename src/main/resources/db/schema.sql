-- 创建数据库
CREATE DATABASE IF NOT EXISTS crm_tcc_message DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE crm_tcc_message;

-- 事务消息表
DROP TABLE IF EXISTS `transaction_message`;
CREATE TABLE `transaction_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `message_id` varchar(64) NOT NULL COMMENT '消息唯一标识，全局唯一',
  `topic` varchar(64) NOT NULL COMMENT '消息主题，用于区分不同业务队列',
  `message_body` text NOT NULL COMMENT '消息体内容，JSON格式存储',
  `biz_id` varchar(64) NOT NULL COMMENT '业务ID，关联业务方本地事务',
  `biz_type` varchar(32) NOT NULL COMMENT '业务类型，用于回查路由',
  `status` tinyint NOT NULL COMMENT '消息状态：1-待确认 2-已确认 3-已取消 4-已投递 5-已消费 6-消费失败',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '重试次数',
  `next_retry_time` datetime DEFAULT NULL COMMENT '下次重试时间',
  `remark` varchar(256) DEFAULT NULL COMMENT '备注，存储失败原因等信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记 0-未删除 1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_message_id` (`message_id`) COMMENT '消息ID唯一索引，保证幂等',
  KEY `idx_status` (`status`) COMMENT '状态索引，加速定时任务筛选',
  KEY `idx_next_retry_time` (`next_retry_time`) COMMENT '重试时间索引，加速定时任务查询',
  KEY `idx_biz_id_type` (`biz_id`,`biz_type`) COMMENT '业务ID+类型索引，支持业务方回查'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='事务消息主表';
