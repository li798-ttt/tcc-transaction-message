package com.crm.tcc.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus框架配置
 * 注册分页插件，支持物理分页查询
 * 适配MySQL数据库方言，保证分页语法正确性
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 注册MyBatis-Plus拦截器
     * 添加分页内部拦截器，自动处理分页SQL拼接
     *
     * @return 拦截器实例
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
