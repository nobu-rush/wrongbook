# 错题本 WrongBook 设计说明（两页版）

> 篇幅按 A4 两页控制：第 1 页讲问题与总体设计，第 2 页讲数据、取舍与边界。
> 对应代码版本 0.3.0；实现位于 `src/main/java/com/zry/wrongbook`。

## 第 1 页：问题与总体设计

### 1. 背景与目标

练习用的错题通常散落在纸面、聊天记录里，既不能按科目统计，也不方便回看。本项目把错题收进一个单机控制台程序：录入、查询、删除、按科目统计，并能对某道题生成 AI 讲解。

目标：

- 单机、零前端、可离线演示的错题管理工具；
- 作为分层设计（ui / service / repository）与 JDBC、JSON 的教学样例；
- AI 能力可插拔：无 Key、有 Key、断网三种状态都能跑通主流程。

非目标：多用户、并发写、云同步、权限体系。

### 2. 需求与用例

| 用例 | 输入 | 输出/行为 |
| --- | --- | --- |
| 录入错题 | 科目、题目、答案 | 校验后入库，返回带 id 的记录 |
| 查看全部 | 无 | 按 id 升序列表 |
| 按编号查询 | id | 命中返回，未命中提示不存在 |
| 按科目统计 | 无 | `Map<科目, 数量>` |
| 删除 | id | 返回是否删除成功 |
| AI 讲解 | id | 取题 → 调模型 → 输出讲解，失败降级 |

非功能要求：

- 启动即校验：数据库不可用时尽快给出可操作提示，而不是等用户点菜单才报错；
- 离线可演示：无网络时 AI 讲解降级为 Mock，菜单仍可用；
- 密钥不入库：数据库密码与 AI Key 只从环境变量、JVM 参数或本地配置文件读取。

### 3. 总体架构

~~~text
┌──────────────┐   ┌──────────────────┐   ┌──────────────────────┐
│  ui          │→ │  service          │→ │  repository           │
│ WrongBookApp │  │ WrongBookService  │  │ 接口 + 内存/JDBC 实现  │
│ AiService    │  │ AiServiceFactory  │  │ DbConfig              │
└──────────────┘   └──────────────────┘   └──────────────────────┘
~~~

| 层 | 职责 | 不做什么 |
| --- | --- | --- |
| ui | 菜单、输入输出、异常兜底 | 不校验业务、不碰 SQL |
| service | 业务规则、长度/空值校验、编排 | 不打印、不持久化 |
| repository | 存取、SQL、ID 分配 | 不做业务判断 |
| jdbc/util | 连接配置、编码适配 | 不感知业务 |

### 4. 关键流程

录入：读入 → `service.add` 校验（非空、≤50/500/500 码点）→ `repository.save` → 返回带 id 的实体 → ui 打印。

AI 讲解：`AiServiceFactory` 按 Key 选实现 → `FallbackAiService` 调 HTTP → 成功返回原文；异常则打印原因并转 Mock → `stateOf()` 把状态映射为「无 Key / 有 Key / 断网降级」。

## 第 2 页：数据、取舍与边界

### 5. 数据设计

~~~sql
wrong_book(
  id BIGINT PK AUTO_INCREMENT,
  subject VARCHAR(50) NOT NULL,
  question VARCHAR(500) NOT NULL,
  answer VARCHAR(500) NOT NULL,
  wrong_count INT NOT NULL DEFAULT 1,
  KEY idx_subject(subject)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
~~~

- 内存版用自增计数器，MySQL 版用 `AUTO_INCREMENT`；两者都只保证唯一递增，不保证连续。
- 长度上限同时约束在 service 校验与列定义上，避免“应用能存、数据库截断”。
- 统计用 `GROUP BY subject ORDER BY MIN(id)`，与内存版“首次出现顺序”对齐。

### 6. 设计取舍

| 决策 | 备选 | 选择理由 | 代价 |
| --- | --- | --- | --- |
| 手写 JDBC + 接口 | MyBatis / JPA | SQL 透明、零魔法、依赖少，适合教学 | 样板代码多、无自动映射 |
| 内存与 JDBC 双实现 | 只做数据库版 | 无 MySQL 环境也能演示，接口价值可验证 | 两套实现要维护相同语义 |
| 配置优先级 env > -D > file > 默认 | 只读配置文件 | 便于 CI/容器覆盖，密码不入库 | 首次运行必须显式配置 |
| 密码无默认值 | 默认 root/123456 | 避免“能跑但泄露”的坏习惯 | 新手首次启动会报错 |
| AI 用 Factory + 装饰器 + State | 在菜单里写 if/else | 离线可演示、失败不阻断、状态展示统一 | 状态判断分散在两处，需 `stateOf` 汇总 |
| 异常分层：`IllegalArgumentException` / `WrongBookDataException` / ui 兜底 | 统一 catch Exception | 用户输入错误与基础设施故障提示不同 | 需要约定异常语义 |
| 每次操作新建连接，无连接池/事务 | HikariCP + 事务 | 单用户控制台，简单即可 | 性能一般，多语句无原子性 |
| 控制台编码自适应 | 强制 UTF-8 | 兼容 Windows GBK 终端 | 仍可能需要手动覆盖 |

### 7. 异常与降级

- 启动期：`ping()` 先连一次，失败立即提示“建库/配置”，而不是等用户点菜单。
- 运行期：单次操作失败只提示，不退出主循环。
- AI：任何异常都降级为 Mock，并保留 `fallbackCount()` 便于观察。

### 8. 验证方式

- 手工用例覆盖 6 个菜单项 + `--memory` 模式；
- 三个演示类分别验证 JDBC 链路、注入防护、AI 三态；
- 已知缺口：无自动化测试（`src/test` 尚未建立），后续可用 JUnit 5 + Testcontainers 补 repository 集成测试。

### 9. 已知限制与演进

- 无并发控制、无事务、无分页；数据量大时需连接池与索引优化。
- `Question` 与 `WrongBook` 两套代码并存，属于教学对照，后续可收敛。
- 演进方向：repository 增加分页/模糊查询 → 引入连接池 → 补集成测试 → 再考虑 Web 化。
