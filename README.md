# 58CRM 分布式事务消息服务（58crm-tcc-message）

面向 CRM 多业务线的分布式事务消息中间件，基于 **TCC 事务模型** 实现最终一致性，采用
「MySQL 持久化存储 + Redis 队列缓冲」的双载体架构，兼顾数据可靠性与高并发吞吐能力。

## 核心流程

遵循半消息事务机制：

1. **Try 阶段**：业务方先发送半消息至消息服务，服务端将消息标记为待确认状态并持久化。
2. **Confirm/Cancel 阶段**：业务方执行本地事务后调用确认接口提交事务结果。
3. **投递**：确认成功的消息被投递至 Redis 队列，由消费端异步拉取消费。
4. **回查兜底**：针对超时未确认的消息，定时任务主动回调业务方回查事务状态，保证事务闭环。

针对高并发场景，通过 Redis 队列削峰填谷，结合异步线程池实现消息批量投递与消费；
基于消息唯一 ID 实现全链路幂等校验，从生产、投递到消费全链路解决消息重复与丢失问题。

## 技术选型

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| Spring Boot | 2.7.18 | 服务基础框架 |
| MySQL | 8.0 | 事务消息持久化存储 |
| Redis + Redisson | 3.20.0 | 消息队列载体、幂等标记、分布式锁 |
| MyBatis-Plus | 3.5.3.1 | 持久层框架 |
| Spring AOP | - | 注解式事务消息接入 |

## 项目结构

```
58crm-tcc-message
├── pom.xml
└── src
    ├── main
    │   ├── java/com.crm.tcc
    │   │   ├── TccMessageApplication.java      # 启动类
    │   │   ├── common                          # 常量/枚举/异常/统一响应
    │   │   ├── config                          # MyBatis-Plus/Redisson/线程池配置
    │   │   ├── entity                          # 事务消息实体
    │   │   ├── mapper                          # 数据访问层
    │   │   ├── service(+impl)                  # 核心服务
    │   │   ├── aop                             # 事务消息注解与切面
    │   │   ├── controller                      # HTTP 接入接口
    │   │   ├── task                            # 回查/重试定时任务
    │   │   └── consumer                        # 示例消费端
    │   └── resources
    │       ├── application.yml
    │       └── db/schema.sql
    └── test/java/com/crm/tcc/TccMessageTest.java
```

## 启动与使用

1. **环境准备**：JDK 1.8+、MySQL 8.0、Redis 6.x，执行 `src/main/resources/db/schema.sql` 初始化数据库。
2. **配置修改**：根据本地环境修改 `application.yml` 中数据库与 Redis 的连接地址、账号密码。
3. **服务启动**：运行 `TccMessageApplication` 启动类，服务默认端口 8080，上下文路径 `/tcc-message`。
4. **构建打包**：`mvn clean package -DskipTests`，产物位于 `target/58crm-tcc-message-1.0.0.jar`。

### 接入方式

**方式一：接口调用**（基础路径 `http://localhost:8080/tcc-message`）

| 接口 | 方法 | 说明 |
| --- | --- | --- |
| `/api/message/half` | POST | 发送半消息（Try），Body 为消息 JSON，返回 messageId |
| `/api/message/confirm?messageId=xxx` | POST | 确认消息（Confirm） |
| `/api/message/cancel?messageId=xxx` | POST | 取消消息（Cancel） |
| `/api/message/consume/confirm?messageId=xxx` | POST | 消费确认 |
| `/api/message/consume/fail?messageId=xxx&failReason=xxx` | POST | 消费失败上报 |
| `/api/message/detail?messageId=xxx` | GET | 查询消息详情 |

**方式二：注解接入**

在业务方法上标注 `@TransactionalMessage(topic = "...", bizType = "...")`，
方法执行前自动发送半消息，正常返回自动确认，抛出异常自动取消，业务代码零侵入。

### 扩展说明

- 实际业务中需完善事务回查逻辑（`handleTransactionCheck`），根据 `bizType` 调用对应业务系统的回查接口。
- 消费逻辑按业务场景重写 `doConsume` 方法（参考 `DemoMessageConsumer`）即可。

## 消息状态流转

```
待确认(PENDING_CONFIRM) ──确认──▶ 已确认(CONFIRMED) ──投递──▶ 已投递(DELIVERED) ──消费──▶ 已消费(CONSUMED)
        │                                                                    │
        └──取消──▶ 已取消(CANCELED)                                ┌──失败──▶ 消费失败(CONSUME_FAILED) ──重试──▶ 已投递
```
