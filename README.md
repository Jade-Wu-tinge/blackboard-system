# Blackboard System

## 1. 项目简介

本项目是一个基于黑板架构的多小车协作系统后端，用于验证多小车在共享地图、任务分配、路径生成、冲突协调和显示快照生成中的基础流程。

系统采用：

- Redis 作为 Blackboard 黑板共享数据存储。
- RabbitMQ 作为 MQ 事件通知。
- Spring Boot 作为后端框架。
- JSON 作为 Redis 和 MQ 中复杂对象的统一表示格式。
- 后端统一使用二维 `GridPosition(x, y)`；Unity 显示层可根据地图中的 `elevation` 做 2.5D 展示。

## 2. 当前实现范围

正式实现模块：

- `BlackboardService` / `RedisBlackboardService`：黑板读写服务。
- `EventPublisher` / `RabbitEventPublisher`：MQ 事件发布。
- `TaskPlanningKSImpl`：任务规划知识源。
- `CoordinationRecoveryKSImpl`：协调恢复知识源。
- `SystemController`：单步调度控制器。
- `ViewDTOAssembler`：显示快照组装器。

测试桩模块：

- `MockNavigatorKS`：模拟导航器，根据 `NavigationRequest` 生成简单曼哈顿路径。
- `MockRobotAgent`：模拟小车执行器，根据路径写入 `nextPosition`，并根据命令模拟移动。
- `BlackboardTestController`：测试接口集合，不是正式业务接口。

## 3. 项目包结构说明

```text
common              通用基础类
common.blackboard   Redis key 常量
domain              核心数据结构
enums               状态枚举
blackboard          黑板服务接口和 Redis 实现
mq                  MQ 事件发布接口和 RabbitMQ 实现
config              Redis / RabbitMQ 配置
ks                  知识源实现
mock                测试桩模块
controller          测试接口和系统调度控制器
view                显示快照组装
```

## 4. 核心数据流

```text
/test/init 初始化地图和小车
    ↓
TaskPlanningKS 根据 FRONTIER 给 IDLE 小车分配任务
    ↓
生成 TaskInfo 和 NavigationRequest
    ↓
MockNavigatorKS 根据 NavigationRequest 生成 NavigationPlan 和 RobotState.path
    ↓
MockRobotAgent 根据 path 写入 nextPosition
    ↓
CoordinationRecoveryKS 检测冲突和异常，写入 RobotCommand 和 ConflictRecord
    ↓
MockRobotAgent 根据 RobotCommand 模拟移动
    ↓
ViewDTOAssembler 生成 SimulationStateViewDTO
    ↓
SystemController.tick 统一调度上述流程
```

## 5. Redis Key 说明

| Key | 含义 |
| --- | --- |
| `map:state` | 全局地图状态 |
| `robot:ids` | 所有机器人 id 集合 |
| `robot:state:{robotId}` | 单个机器人状态 |
| `task:ids` | 所有任务 id 集合 |
| `task:info:{taskId}` | 单个任务信息 |
| `navigation:request:ids` | 所有导航请求 id 集合 |
| `navigation:request:{requestId}` | 单个导航请求 |
| `navigation:plan:ids` | 所有导航结果 id 集合 |
| `navigation:plan:{planId}` | 单个导航结果 |
| `conflict:ids` | 所有冲突/异常 id 集合 |
| `conflict:record:{conflictId}` | 单个冲突/异常记录 |
| `simulation:view:latest` | 最新 Unity 显示快照 |

## 6. MQ 事件说明

当前主要事件类型：

- `TASK_ASSIGNED`
- `NAVIGATION_REQUEST_CREATED`
- `NAVIGATION_PLAN_CREATED`
- `ROBOT_NEXT_POSITION_UPDATED`
- `COMMAND_UPDATED`
- `CONFLICT_DETECTED`
- `REPLAN_REQUIRED`
- `VIEW_REFRESH_REQUIRED`

MQ 只发送轻量 `SystemEvent`，不发送完整业务对象。接收方应根据 `SystemEvent.refId` 到 Redis 黑板读取完整数据。

## 7. 环境启动说明

启动 Redis 和 RabbitMQ：

```powershell
docker compose up -d
```

验证容器：

```powershell
docker ps
```

启动 Spring Boot：

```powershell
.\mvnw.cmd spring-boot:run
```

## 8. 最小验收命令

建议先清空 Redis，再执行完整链路：

```powershell
docker exec -it blackboard-redis redis-cli FLUSHALL

curl.exe -X POST http://localhost:8080/test/init
curl.exe -X POST http://localhost:8080/test/tick
curl.exe http://localhost:8080/test/robots
curl.exe http://localhost:8080/test/tasks
curl.exe http://localhost:8080/test/navigation-requests
curl.exe http://localhost:8080/test/navigation-plans
curl.exe http://localhost:8080/test/conflicts
curl.exe http://localhost:8080/test/view
```

预期结果：

- 小车 `position` 至少移动一步。
- 任务状态进入 `EXECUTING`。
- `NavigationRequest` 和 `NavigationPlan` 存在。
- `SimulationStateViewDTO` 中 `map`、`cars`、`tasks` 不为空。

## 9. 冲突测试接口说明

以下接口只用于测试 `CoordinationRecoveryKS`，不是正式业务接口：

- `POST /test/force-next-position-conflict`
- `POST /test/force-head-on-conflict`
- `POST /test/force-obstacle-conflict`
- `POST /test/force-path-failed`
- `POST /test/force-robot-stuck`
- `POST /test/force-robot-offline`
- `POST /test/force-invalid-position`

典型测试流程：先调用某个 `force-*` 接口制造场景，再调用 `POST /test/detect-recover`，最后通过 `GET /test/robots` 和 `GET /test/conflicts` 查看裁决结果。

## 10. 后续联调说明

- `MockNavigatorKS` 后续可替换为正式 `NavigatorKS`。
- `MockRobotAgent` 后续可替换为正式 `RobotAgent`。
- Unity 可读取 `SimulationStateViewDTO`，或临时通过 `/test/view` 查看对应数据结构。
- MQ 事件仅作为通知，完整数据仍从 Redis 黑板读取。
