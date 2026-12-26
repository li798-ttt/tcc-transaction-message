package com.crm.tcc;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 分布式事务消息服务启动入口
 * 开启定时任务支持，用于执行消息回查与重试投递逻辑
 * 扫描Mapper接口包路径，自动注册数据访问层Bean
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.crm.tcc.mapper")
public class TccMessageApplication {

    public static void main(String[] args) {
        SpringApplication.run(TccMessageApplication.class, args);
    }
}
