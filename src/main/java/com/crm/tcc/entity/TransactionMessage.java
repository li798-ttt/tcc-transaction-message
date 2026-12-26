package com.crm.tcc.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 事务消息实体类
 * 对应数据库transaction_message表，映射消息全量字段
 * 用于消息数据在各层之间的传递与持久化
 */
@Data
@TableName("transaction_message")
public class TransactionMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID，数据库自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 消息唯一标识，全局唯一，用于幂等校验与消息追踪
     * 由业务方生成或服务端自动生成
     */
    private String messageId;

    /**
     * 消息主题，用于区分不同业务队列
     * 消费端按主题订阅对应消息
     */
    private String topic;

    /**
     * 消息体内容，JSON格式存储业务数据
     * 采用文本类型支持大容量业务数据
     */
    private String messageBody;

    /**
     * 业务ID，关联业务方本地事务主键
     * 用于事务回查时定位业务数据
     */
    private String bizId;

    /**
     * 业务类型，用于回查接口路由与业务分类统计
     */
    private String bizType;

    /**
     * 消息状态，对应MessageStatusEnum枚举值
     */
    private Integer status;

    /**
     * 重试次数，记录消息投递与消费的重试次数
     * 达到最大重试次数后不再自动重试，转入人工处理
     */
    private Integer retryCount;

    /**
     * 下次重试时间，定时任务按该时间筛选待重试消息
     * 实现指数退避重试策略
     */
    private LocalDateTime nextRetryTime;

    /**
     * 备注信息，存储失败原因、处理记录等辅助信息
     */
    private String remark;

    /**
     * 创建时间，消息生成时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间，状态变更时自动更新
     */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除标记，0-未删除，1-已删除
     * 采用逻辑删除保留历史数据，便于问题追溯
     */
    @TableLogic
    private Integer deleted;
}
