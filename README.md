# 错题本 WrongBook（Maven 版 v0.3）

> 同一套控制台程序，支持两种数据源：
>
> - **内存版**：用 `ArrayList» 保存，进程退出就清空，适合没有 MySQL 的环境；
> - **MySQL 版**：通过 JDBC 把错题存进 `wrongbook.wrong_book» 表，重启后数据还在。
>
> 两种模式共用 service、ui 和菜单，只替换 repository 实现。JDBC 的完整说明见
> [docs/step3-jdbc.md](docs/step3-jdbc.md)，SQL 注入演示见
> [docs/sql-injection.md](docs/sql-injection.md)，架构与设计取舍见 [docs/design.md](docs/design.md)。

## 功能

- 录入错题（科目、题目、答案，编号由仓库自动分配）
- 查看全部错题
- 按编号查询
- 按科目统计数量
- 按编号删除
- AI 讲解（菜单 6）：按 `WRONGBOOK_AI_API_KEY» 选实现——无 Key→Mock、有 Key→HTTP、断网→自动降级，菜单标题显示当前状态
- 默认 MySQL，数据重启后还在；加 `--memory» 可切到临时内存模式
- 数据库连接信息支持环境变量、JVM 参数和本地 `config.properties»，不把密码提交到 Git

## 技术栈

| 组件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 25 | 编译与运行（`maven.compiler.release=25»） |
| Maven | 3.9+（自带 Wrapper 3.9.11） | 没装 Maven 也能构建，首次自动下载 |
| MySQL Connector/J | 8.4.0 | JDBC 驱动，不打包进 jar |
| Gson | 2.11.0 | JSON 序列化（json 演示类） |
| MySQL | 8.0 / 8.4 | 默认数据源；内存模式不需要 |

## 环境要求

- JDK 25（`java -version» 确认）
- MySQL 8.0 / 8.4（默认数据源；只用内存版时不需要）
- Maven 3.9+（可选）。项目自带 Maven Wrapper，没装 Maven 也能构建
- 终端需支持 UTF-8 或 GBK，程序会按 `stdin.encoding» 自动适配（见“VS Code 运行与中文输入”）

## 目录结构

```text
wrongbook/
├─ pom.xml
├─ mvnw / mvnw.cmd          Maven Wrapper（首次运行自动下载 Maven）
├─ config.properties.example 数据库配置模板（复制成 config.properties 使用）
├─ .mvn/wrapper/            Wrapper 配置
├─ sql/wrongbook.sql        建库建表脚本 + 示例数据
├─ src/main/java/com/zry/wrongbook/
│  ├─ entity/      WrongBookItem、Question（只装数据）
│  ├─ repository/  WrongBookRepository 接口
│  │               InMemoryWrongBookRepository（内存实现）
│  │               JdbcWrongBookRepository（MySQL 实现）
│  │               JdbcQuestionBook（Question 的 JDBC 版）
│  │               WrongBookDataException（统一的运行时数据异常）
│  ├─ service/     WrongBookService（校验、调用仓库、删除）
│  │               AiService（讲解接口）、MockAiService（离线）、
│  │               HttpAiService（联网）、AiServiceFactory（按环境变量选实现）、
│  │               FallbackAiService（失败降级）、AiServiceException
│  ├─ jdbc/        DbConfig（连接配置）、JdbcQueryDemo、JdbcRepositoryDemo
│  ├─ ui/          WrongBookApp（正式菜单）、Main 和两个 Demo（演示）
│  └─ util/        IdGenerator（v0.1 的编号工具）、ConsoleEncoding（控制台编码）
├─ docs/           设计说明、学习笔记与运行日志
└─ .vscode/        VS Code 工作区配置
```

## 快速开始

以下命令都在项目根目录（`pom.xml» 所在目录）执行。

### 1. 建库建表

在 MySQL 客户端里执行 [sql/wrongbook.sql](sql/wrongbook.sql)。用命令行时，推荐让
mysql 客户端自己读文件（PowerShell 不支持 `<» 重定向）：

```powershell
mysql -u root -p --default-character-set=utf8mb4 -e "source sql/wrongbook.sql"
```

脚本会创建 `wrongbook» 库、`wrong_book» 表和一条“数学”示例数据。
重复执行时 `CREATE ... IF NOT EXISTS» 不会报错，示例数据也不会重复插入。

### 2. 配置数据库（必填）

默认地址是 `127.0.0.1:3306/wrongbook»、用户 `root»，但**密码没有默认值**。
先复制模板，再填入自己的密码：

```powershell
Copy-Item config.properties.example config.properties
notepad config.properties
```

`config.properties» 已加入 `.gitignore»，不会提交密码。也可以不改文件，用环境变量：

```powershell
$env:WRONGBOOK_DB_USER = "root"
$env:WRONGBOOK_DB_PASSWORD = "你的密码"
```

优先级：环境变量 → JVM 参数（`-Dwrongbook.db.*»）→ `config.properties» → 默认地址/用户名。
密码必须由前三者之一提供；完全不配置密码时，程序会直接提示配置错误。

如果从别的目录启动，可以用下面的参数指定配置文件位置：

```powershell
java "-Dwrongbook.config=D:\code\wrongbook\wrongbook\config.properties" ...
```

### 3. 构建

```powershell
.\mvnw.cmd -q clean package
```

第一次运行 Wrapper 会自动下载 Maven 3.9.11 到本机缓存。macOS / Linux / Git Bash 用
`./mvnw» 代替 `.\mvnw.cmd»。

`clean package» 会把源码编译到 `target/classes»，并打出可执行 jar
`target/wrongbook-0.3.0.jar»（主类 `com.zry.wrongbook.ui.WrongBookApp»）。

### 4. 运行

**MySQL 版（默认，数据会保存）**：jar 里没有打包 MySQL 驱动，运行时把驱动 jar
一起放进 classpath。驱动由 Maven 下载到本机仓库，路径一般如下：

```powershell
$connector = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"
java -cp "target/wrongbook-0.3.0.jar;$connector" com.zry.wrongbook.ui.WrongBookApp
```

**内存版（临时，不保存）**：

```powershell
java -jar target/wrongbook-0.3.0.jar --memory
```

macOS / Linux 把 classpath 里的 `;» 换成 `:»。开发时也可以直接用 `target/classes»
代替 jar：

```powershell
java -cp "target/classes;$connector" com.zry.wrongbook.ui.WrongBookApp
```

菜单里的 1~6 和 0 两种模式完全一样。启动时会打印当前数据源和已有错题数量，
看到“内存（退出后清空）”就说明当前是临时模式。

### 5. VS Code 运行与中文输入

项目在 [.vscode/launch.json](.vscode/launch.json) 里准备了几个启动配置：

- **WrongBookApp (MySQL, 默认)**：默认配置，数据落库；
- **WrongBookApp (内存, 临时)**：带 `--memory»，退出即清空；
- **JdbcRepositoryDemo (MySQL 自测)**、**SqlInjectionDemo**、**GsonQuestionDemo**、
  **SerializedNameDemo**、**AiStatesDemo (三状态)**：对应各节课的演示类。

从 VS Code 的 Run and Debug 面板选择配置运行，**不要用 Run Java 的 internal
console**；配置已经指定 `integratedTerminal»。

> **踩坑：`java.lang.Error: Unresolved compilation problems: ... cannot be resolved
> to a type»**
> 这不是源码少写 import，而是启动配置指到了一个“临时项目”：`mainClass» 变成
> `main.java.com.zry...»、`projectName» 带一串哈希，说明 Java 扩展把 `src» 当成了
> 源码根，编译出的带错字节码还留在 `bin/» 里被反复复用。处理办法：把 `mainClass»
> 改回 `com.zry.wrongbook.jdbc.JdbcRepositoryDemo»、`projectName» 改回 `wrongbook»，
> 删掉 `bin/»（Maven 的产物在 `target/classes»），再在命令面板执行
> **Java: Clean Java Language Server Workspace** 重新导入。

应用启动时会按 Java 探测到的控制台输入编码来选择：

- `stdin.encoding=ms936»（代码页 936，GBK）→ 输入输出都用 GBK；
- `stdin.encoding=UTF-8»（代码页 65001）→ 输入输出都用 UTF-8。

所以一般**不要**再手动加 `-Dstdout.encoding=UTF-8»，否则容易出现“程序写 UTF-8、
终端按 GBK 显示”的乱码（就是 `璇峰厓...» 那种）。如果自动判断不对，可以强制指定：

```powershell
java "-Dwrongbook.console.encoding=GBK" -cp "target/classes;$connector" com.zry.wrongbook.ui.WrongBookApp
# 或者
java "-Dwrongbook.console.encoding=UTF-8" -cp "target/classes;$connector" com.zry.wrongbook.ui.WrongBookApp
```

先用 `chcp» 看终端到底是什么代码页，再选对应的值。

### 6. 跑 JDBC 自测（可选）

这个类会真实插入一条“联调测试”数据，查询、统计后再删掉，用来确认仓库和数据库都通：

```powershell
java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.JdbcRepositoryDemo
```

只演示一条查询的入门版：

```powershell
java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.JdbcQueryDemo
```

### 7. 错题讲解演示（可选，默认不联网）

菜单第 6 项“AI 讲解”就是这条链路：按编号取出一道题，调 `AiService» 生成讲解。
**用哪个实现由环境变量 `WRONGBOOK_AI_API_KEY» 决定**（`AiServiceFactory» 里只有这一条规则），
对应三种运行状态：

| 状态 | 触发条件 | 实际用的实现 | 界面上能看到 |
| --- | --- | --- | --- |
| 无 Key | 没配 `WRONGBOOK_AI_API_KEY» | `MockAiService» | 菜单标题 `AI：无 Key»，不联网、输出固定 |
| 有 Key | 配了 key，接口调得通 | `HttpAiService»（外面包 `FallbackAiService»） | 菜单标题 `AI：有 Key»，讲解放大模型原文 |
| 断网 | 配了 key，但超时/断网/401 | 本次改用 `MockAiService» | 菜单标题变 `AI：断网降级»，并打印失败原因 |

断网时的输出（菜单不会卡住，也不会退出）：

```text
[AI] 真实 AI 调用失败：调用 AI 接口失败：http://127.0.0.1:9/chat/completions（ConnectException）
[AI] 已降级为本地 Mock 讲解（离线模板，内容仅作演示），菜单不受影响。
【题目】1+1=?
【科目】math（已错 1 次）
…
```

`AiStatesDemo» 把三种状态一次跑完，**不需要真 key、也不需要真断网**：状态 2 在本机起一个假的
`/chat/completions» 服务（走的是真实 HTTP 代码），状态 3 把假服务关掉，同一个 `HttpAiService»
再调一次就得到 `ConnectException»，自动降级：

```powershell
$gson = "$env:USERPROFILE\.m2\repository\com\google\code\gson\gson\2.11.0\gson-2.11.0.jar"
java "-Dstdout.encoding=UTF-8" -cp "target/classes;$gson" com.zry.wrongbook.ui.AiStatesDemo
```

`AiExplainDemo» 则按“接口 → 实现 → 回退”的顺序讲解：Mock 固定输出、`HttpAiService» 手工
try-catch 回退、`FallbackAiService» 自动降级（第 4 段用一个“必定超时”的 lambda 模拟失败）。
默认只跑 `MockAiService»：不联网、不要 key、同一道题每次输出完全一样，适合课堂演示。

```powershell
java "-Dstdout.encoding=UTF-8" -cp "target/classes;$gson" com.zry.wrongbook.ui.AiExplainDemo
```

想真实调用大模型时，把 key 配成**系统环境变量**（管理员 PowerShell 执行一次，之后新开的终端都能读到）：

```powershell
[Environment]::SetEnvironmentVariable('WRONGBOOK_AI_API_KEY', '你的key', 'Machine')
```

默认对接智谱 GLM，所以只需要 key；换服务商或模型时再加两个变量（同样可用 `-D» 传）：

```powershell
[Environment]::SetEnvironmentVariable('WRONGBOOK_AI_BASE_URL', 'https://open.bigmodel.cn/api/paas/v4', 'Machine')
[Environment]::SetEnvironmentVariable('WRONGBOOK_AI_MODEL', 'glm-4-flash', 'Machine')
```

接口走 OpenAI 兼容的 `/chat/completions»，DeepSeek、通义、Kimi、OpenAI 只改地址和模型名：

| 服务商 | BASE_URL | MODEL 示例 |
| --- | --- | --- |
| 智谱 GLM（默认） | `https://open.bigmodel.cn/api/paas/v4» | `glm-4-flash» |
| DeepSeek | `https://api.deepseek.com» | `deepseek-chat» |
| 通义千问 | `https://dashscope.aliyuncs.com/compatible-mode/v1» | `qwen-plus» |

key 只从环境变量或 `-Dwrongbook.ai.apiKey=...» 读取，不写进代码，也不要提交到 Git。
报 `HTTP 401» 基本是 key 和服务商对不上：key 必须属于 BASE_URL 那一家。

## 常见问题（FAQ）

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 启动提示「配置错误：未配置数据库密码」 | 环境变量、JVM 参数、`config.properties» 都没有密码 | 设置 `WRONGBOOK_DB_PASSWORD»，或复制 `config.properties.example» 后填写 |
| 提示「数据库初始化失败：连接数据库失败」 | MySQL 未启动、库没建、端口或账号不对 | 先执行 `sql/wrongbook.sql»，再用 `mysql -h127.0.0.1 -uroot -p» 验证 |
| `ClassNotFoundException: com.mysql.cj.jdbc.Driver» | jar 里没打包驱动 | 按“运行”一节把 connector 加进 `-cp» |
| 中文乱码 | 终端代码页与程序编码不一致 | `chcp» 确认：936 用 `-Dwrongbook.console.encoding=GBK»，65001 用 `UTF-8» |
| 编号出现 1、19、20 不连续 | `AUTO_INCREMENT» 的正常行为 | 无需处理，原因见“说明” |
| `HTTP 401» | Key 与服务商 `BASE_URL» 不匹配 | 确认 Key 属于该服务商后再配 |

## 运行其它演示类（不打包）

```powershell
java -cp target/classes com.zry.wrongbook.ui.StepTwoDemo
java -cp target/classes com.zry.wrongbook.ui.CountByTagDemo
java -cp target/classes com.zry.wrongbook.ui.Main
```

> 控制台编码由 `WrongBookApp» 里的 `ConsoleEncoding» 统一处理：
> 先看 `chcp»，936 用 GBK、65001 用 UTF-8，输入和输出保持一致。
> 如果老式 cmd 仍然乱码，先执行 `chcp» 确认代码页，再用
> `-Dwrongbook.console.encoding=GBK»（或 `UTF-8»）强制指定。

IDEA 直接打开 `pom.xml» 即可自动识别为 Maven 项目；运行时如果中文异常，
优先检查终端代码页，必要时在 Run Configuration 的 VM options 里加
`-Dwrongbook.console.encoding=GBK» 或 `-Dwrongbook.console.encoding=UTF-8»。

## 演示入口

| 类 | 演示内容 |
| --- | --- |
| `ui/WrongBookApp» | 正式控制台程序（菜单 1-6、0 退出；默认 MySQL，`--memory» 切内存） |
| `jdbc/JdbcQueryDemo» | 用 PreparedStatement 查询“数学”错题，JDBC 入门 |
| `jdbc/JdbcRepositoryDemo» | 真实走一遍 JDBC 仓库的增、查、统计、删，并清理测试数据 |
| `jdbc/SqlInjectionDemo» | 字符串拼接注入 vs PreparedStatement 修复（只读演示） |
| `ui/Main» | 集合版录入 5 条、打印、按编号查询 |
| `ui/StepTwoDemo» | 增强 for 删除引发 CME、Iterator.remove 正确删除、导入按编号去重 |
| `ui/CountByTagDemo» | HashMap + merge 按标签统计，结果按字典序输出 |
| `json/GsonQuestionDemo» | Gson 双向转换：JSON ⇄ Question、往返校验、`TypeToken» 读写列表 |
| `json/SerializedNameDemo» | `@SerializedName» 映射 question_id / wrong_count、`alternate» 兼容旧键、`JsonParser» 读嵌套字段 |
| `ui/AiExplainDemo» | `AiService» 的两种实现 + 手写 try-catch 回退 + `FallbackAiService» 自动降级（第 4 段用必失败的 lambda 演示） |
| `ui/AiStatesDemo» | 三种运行状态一次跑完：无 Key→Mock、有 Key→本地假接口走真实 HTTP、断网→关掉假接口触发降级 |
| `service/AiServiceFactory» | 按 `WRONGBOOK_AI_API_KEY» 选实现；`stateOf()» 统一回答“现在是三种状态里的哪一种” |
| `service/FallbackAiService» | 降级装饰器：先调真实实现，失败打印原因并改调 Mock，`fallbackCount()» 记录降级次数 |

## 说明

- **编号**：内存版由 `InMemoryWrongBookRepository.nextId» 分配，进程重启从 1 开始；
  MySQL 版由表的 `AUTO_INCREMENT» 分配。它只保证递增、唯一，**不保证连续**：
  删除记录、事务回滚或自增分配失败都会留下空号，所以看到 `1、19、20» 是正常现象，
  不是新增代码把编号算错了。
- **分层**：service 只依赖 `WrongBookRepository» 接口。内存版换数据库版时，
  `WrongBookService» 和 `WrongBookApp» 的业务代码不需要改。
- **SQL 注入**：所有带参数的 SQL 都用 `PreparedStatement» 的 `?» 占位符，不拼字符串。
- **连接**：每次操作打开一条连接，try-with-resources 自动关闭；单条语句自动提交。
  数据量大或需要多条语句一起成功/失败时，再引入连接池和事务。
- `Question*» 是集合练习代码，`WrongBook*» 是分层版本；两者都保留用于对照学习。
- 统计排序：内存版按科目首次出现顺序，MySQL 版用 `ORDER BY MIN(id)» 保持同样顺序；
  按标签统计用字符串码点顺序（不是拼音）。
