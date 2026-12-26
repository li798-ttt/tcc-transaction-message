package com.crm.tcc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.crm.tcc.entity.TransactionMessage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 事务消息数据访问接口
 * 继承MyBatis-Plus BaseMapper获得基础CRUD能力
 * 扩展自定义查询方法，满足定时任务、状态查询等特殊场景
 */
public interface TransactionMessageMapper extends BaseMapper<TransactionMessage> {

    /**
     * 查询超时未确认的消息列表
     * 筛选创建时间早于超时时间且状态为待确认的消息
     * 按创建时间升序排列，优先处理更早的消息
     *
     * @param timeoutTime 超时时间临界点
     * @param limit       查询条数限制
     * @return 超时待确认消息列表
     */
    @Select("SELECT * FROM transaction_message WHERE status = 1 AND create_time < #{timeoutTime} AND deleted = 0 ORDER BY create_time ASC LIMIT #{limit}")
    List<TransactionMessage> selectTimeoutPendingMessages(@Param("timeoutTime") LocalDateTime timeoutTime, @Param("limit") Integer limit);

    /**
     * 查询待重试投递的消息列表
     * 筛选状态为消费失败、下次重试时间小于当前时间且未达最大重试次数的消息
     *
     * @param now           当前时间
     * @param maxRetryCount 最大重试次数
     * @param limit         查询条数限制
     * @return 待重试消息列表
     */
    @Select("SELECT * FROM transaction_message WHERE status = 6 AND next_retry_time <= #{now} AND retry_count < #{maxRetryCount} AND deleted = 0 ORDER BY next_retry_time ASC LIMIT #{limit}")
    List<TransactionMessage> selectRetryMessages(@Param("now") LocalDateTime now, @Param("maxRetryCount") Integer maxRetryCount, @Param("limit") Integer limit);
}
