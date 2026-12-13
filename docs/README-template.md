<!--
README 模板（可复用）
用法：复制本文件为仓库根目录 README.md，替换项目名、版本、类名与命令。
下文以本仓库 wrongbook 0.3.0 为填充示例，替换处已在注释中标注。
-->

# 错题本 WrongBook

> 一个练习 Java 分层设计、JDBC 与 JSON 的控制台小项目：默认把错题存进 MySQL，
> 也可以用 `--memory` 跑纯内存版；AI 讲解在无 Key / 有 Key / 断网三种状态下都能工作。

## 功能

- 录入错题（科目、题目、答案，编号由仓库分配）
- 查看全部、按编号查询、按编号删除
- 按科目统计数量
- AI 讲解：无 Key 用 Mock，有 Key 走 HTTP，调用失败自动降级（菜单标题显示当前状态）
- 两种数据源：MySQL（默认，持久化）/ 内存（`--memory`，退出即清空）

## 技术栈

| 组件 | 版本 | 用途 |
| --- | --- | --- |
| JDK | 25 | 编译与运行（`maven.compiler.release=25`） |
| Maven | 3.9+（自带 Wrapper 3.9.11） | 构建 |
| MySQL Connector/J | 8.4.0 | JDBC 驱动 |
| Gson | 2.11.0 | JSON 序列化 |
| MySQL | 8.0 / 8.4 | 数据存储（内存模式不需要） |

## 环境要求

- JDK 25：`java -version` 确认
- MySQL 8.0 / 8.4（仅 MySQL 模式需要）
- Maven 3.9+，或直接使用仓库自带的 `mvnw` / `mvnw.cmd`
- 终端需支持 UTF-8 或 GBK（程序会自动适配，见“常见问题”）

## 目录结构

~~~text
wrongbook/
├─ pom.xml
├─ mvnw / mvnw.cmd              Maven Wrapper
├─ config.properties.example    配置模板（复制为 config.properties）
├─ sql/wrongbook.sql            建库建表 + 示例数据
├─ src/main/java/com/zry/wrongbook/
│  ├─ entity/        WrongBookItem、Question
│  ├─ repository/    WrongBookRepository 接口 + 内存/JDBC 两套实现
│  ├─ service/       WrongBookService、AiService 及三种实现
│  ├─ jdbc/          DbConfig、JDBC 演示类
│  ├─ ui/            WrongBookApp 主程序、各演示入口
│  └─ util/          IdGenerator、ConsoleEncoding
└─ docs/             设计说明与运行日志
~~~

## 快速开始

### 1. 建库建表

~~~bash
mysql -u root -p --default-character-set=utf8mb4 -e "source sql/wrongbook.sql"
~~~

脚本创建 `wrongbook` 库、`wrong_book` 表和一条示例数据；可重复执行，不会重复插入。

### 2. 配置数据库

~~~bash
cp config.properties.example config.properties
# 编辑 config.properties，至少填写 db.password
~~~

`config.properties` 不应提交到 Git。也可以完全用环境变量：

~~~bash
export WRONGBOOK_DB_USER=root
export WRONGBOOK_DB_PASSWORD='你的密码'
~~~

**密码没有默认值**，必须通过环境变量、JVM 参数或配置文件提供，否则启动时直接报配置错误。

### 3. 构建

~~~bash
./mvnw -q clean package        # Windows: .\mvnw.cmd -q clean package
~~~

产物：`target/wrongbook-0.3.0.jar`（主类 `com.zry.wrongbook.ui.WrongBookApp`）。

### 4. 运行

jar 未打包 MySQL 驱动，需要把驱动加入 classpath：

~~~bash
CONNECTOR="$HOME/.m2/repository/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar"
java -cp "target/wrongbook-0.3.0.jar:$CONNECTOR" com.zry.wrongbook.ui.WrongBookApp
~~~

Windows 用 `;` 分隔，路径为 `%USERPROFILE%\.m2\...`。

内存模式（无需数据库）：

~~~bash
java -jar target/wrongbook-0.3.0.jar --memory
~~~

> 懒得手拼 classpath 时：
> `./mvnw -q dependency:build-classpath -Dmdep.outputFile=cp.txt`，
> 然后 `java -cp "target/classes:$(cat cp.txt)" com.zry.wrongbook.ui.WrongBookApp`。

## 配置说明

### 数据库

读取优先级：**环境变量 → JVM 参数 → `config.properties` → 默认值**。

| 来源 | URL | 用户 | 密码 |
| --- | --- | --- | --- |
| 环境变量 | `WRONGBOOK_DB_URL` | `WRONGBOOK_DB_USER` | `WRONGBOOK_DB_PASSWORD` |
| JVM 参数 | `-Dwrongbook.db.url` | `-Dwrongbook.db.user` | `-Dwrongbook.db.password` |
| 配置文件 | `db.url` | `db.user` | `db.password` |
| 默认值 | `jdbc:mysql://127.0.0.1:3306/wrongbook?...` | `root` | 无（必须配置） |

从其他目录启动时，用 `-Dwrongbook.config=/绝对路径/config.properties` 指定配置文件。

### AI 讲解

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `WRONGBOOK_AI_API_KEY` | 无 | 不配则用 Mock；配置后走 HTTP |
| `WRONGBOOK_AI_BASE_URL` | `https://open.bigmodel.cn/api/paas/v4` | OpenAI 兼容地址 |
| `WRONGBOOK_AI_MODEL` | `glm-4-flash` | 模型名 |

同样支持 `-Dwrongbook.ai.apiKey` 等形式；Key 与数据库密码一样只从环境变量/JVM 参数读取。

## 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `配置错误：未配置数据库密码` | 三条来源都没有 `db.password` | 设置 `WRONGBOOK_DB_PASSWORD` 或填写 `config.properties` |
| `数据库初始化失败：连接数据库失败` | MySQL 未启动、库未建、端口/账号错误 | 先跑 `sql/wrongbook.sql`，再用 `mysql -h127.0.0.1 -uroot -p` 验证 |
| `ClassNotFoundException: com.mysql.cj.jdbc.Driver` | jar 未打包驱动 | 按“运行”一节把 connector 加入 `-cp` |
| 中文乱码 | 终端代码页与程序编码不一致 | `chcp` 查看：936 用 `-Dwrongbook.console.encoding=GBK`，65001 用 `UTF-8` |
| 编号不连续（1、19、20） | `AUTO_INCREMENT` 的正常行为 | 无需处理；删除/回滚都会留下空号 |
| VS Code 报 `Unresolved compilation problems` | Java 扩展把 `src` 当源码根，复用了 `bin/` 的错误字节码 | 修正 `mainClass`/`projectName`，删除 `bin/`，执行 “Java: Clean Java Language Server Workspace” |
| `HTTP 401` | Key 与服务商 `BASE_URL` 不匹配 | 确认 Key 属于当前服务商，再改 `WRONGBOOK_AI_BASE_URL` |
| `--memory` 重启后数据消失 | 内存实现的预期行为 | 需要持久化就去掉 `--memory` 并配置 MySQL |

## 演示入口

| 类 | 内容 |
| --- | --- |
| `ui/WrongBookApp` | 正式程序（菜单 1–6、0 退出） |
| `jdbc/JdbcRepositoryDemo` | JDBC 仓库增查统删自测 |
| `jdbc/SqlInjectionDemo` | 字符串拼接注入 vs PreparedStatement |
| `ui/AiStatesDemo` | 无 Key / 有 Key / 断网三态演示 |

## 设计文档

架构与取舍见 [docs/design.md](design.md)。

## License

<!-- 补一个许可证，或写“仅用于课程练习，未授权商用” -->
