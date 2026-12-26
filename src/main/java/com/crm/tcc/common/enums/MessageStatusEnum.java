package com.crm.tcc.common.enums;

import lombok.Getter;

/**
 * 事务消息状态枚举
 * 定义消息全生命周期的所有状态，状态流转严格遵循TCC事务模型
 * 状态流转：待确认 → 已确认 → 已投递 → 已消费
 * 异常分支：待确认 → 已取消；已投递 → 消费失败 → 重试 → 已投递
 */
@Getter
public enum MessageStatusEnum {

    /**
     * 待确认：Try阶段完成，消息已持久化，等待业务方确认事务结果
     */
    PENDING_CONFIRM(1, "待确认"),

    /**
     * 已确认：Confirm阶段完成，业务事务提交成功，消息待投递至队列
     */
    CONFIRMED(2, "已确认"),

    /**
     * 已取消：Cancel阶段完成，业务事务回滚，消息标记为无效
     */
    CANCELED(3, "已取消"),

    /**
     * 已投递：消息已写入Redis队列，等待消费端拉取
     */
    DELIVERED(4, "已投递"),

    /**
     * 已消费：消费端处理完成并提交确认，消息生命周期结束
     */
    CONSUMED(5, "已消费"),

    /**
     * 消费失败：消费端处理异常，等待定时任务重试投递
     */
    CONSUME_FAILED(6, "消费失败");

    /**
     * 状态编码，存储于数据库
     */
    private final Integer code;

    /**
     * 状态描述，用于日志与问题排查
     */
    private final String desc;

    MessageStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /**
     * 根据编码获取对应枚举值
     *
     * @param code 状态编码
     * @return 对应枚举值，编码非法时返回null
     */
    public static MessageStatusEnum getByCode(Integer code) {
        for (MessageStatusEnum value : values()) {
            if (value.getCode().equals(code)) {
                return value;
            }
        }
        return null;
    }
}
