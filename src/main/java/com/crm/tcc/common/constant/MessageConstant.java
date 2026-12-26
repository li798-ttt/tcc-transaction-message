package com.crm.tcc.common.constant;

/**
 * 事务消息全局常量定义
 * 统一管理Redis键前缀、超时时间、队列命名规则等配置
 * 避免硬编码导致的不一致问题，便于后续统一调整
 */
public interface MessageConstant {

    /**
     * Redis消息队列前缀
     * 完整键格式：tcc:message:queue:{topic}
     * 不同主题对应独立队列，实现业务隔离
     */
    String MESSAGE_QUEUE_PREFIX = "tcc:message:queue:";

    /**
     * Redis消费幂等键前缀
     * 完整键格式：tcc:message:consume:{messageId}
     * 存储已消费消息ID，用于消费端去重
     */
    String CONSUME_IDEMPOTENT_PREFIX = "tcc:message:consume:";

    /**
     * Redis分布式锁前缀
     * 完整键格式：tcc:message:lock:{messageId}
     * 用于消息状态变更、投递等操作的并发控制
     */
    String MESSAGE_LOCK_PREFIX = "tcc:message:lock:";

    /**
     * 幂等键默认过期时间，单位秒
     * 24小时过期，兼顾幂等有效性与Redis内存占用
     */
    long IDEMPOTENT_EXPIRE_SECONDS = 86400;

    /**
     * 分布式锁默认持有时间，单位秒
     * 防止异常场景下锁永久占用
     */
    long LOCK_EXPIRE_SECONDS = 30;

    /**
     * 定时任务分页查询每页大小
     * 避免单次查询数据量过大导致数据库压力过高
     */
    int TASK_PAGE_SIZE = 100;
}
