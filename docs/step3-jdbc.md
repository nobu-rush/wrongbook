# 第三步：把错题本接到 MySQL

前两步的错题只存在内存里，程序一退出就没了。截图里已经用 SQL 客户端和
`JdbcQueryDemo` 查通了 `wrongbook.wrong_book`；这一步把“一条查询 Demo”推进成
真正的数据库仓库，让控制台里的录入、查询、统计、删除都落到 MySQL。

运行环境：Windows + JDK 25.0.4.1 + MySQL 8.x。完整运行日志见
[step3-run-output.txt](step3-run-output.txt)。

## 1. 改造前后

| | 改造前（v0.1） | 改造后（v0.2） |
| --- | --- | --- |
| 数据位置 | `ArrayList` | MySQL 表 `wrong_book` |
| 进程退出 | 数据清空 | 数据保留 |
| 编号 | `IdGenerator.nextId()` | 数据库 `AUTO_INCREMENT` |
| 查询全部 | 遍历 List | `SELECT ... ORDER BY id` |
| 按科目统计 | 遍历 + `Map.merge` | `GROUP BY subject` |
| 删除 | `List.removeIf` | `DELETE ... WHERE id = ?` |
| 启动方式 | 直接运行 | 默认 MySQL；加 `--memory` 用内存 |

关键点：**不是把内存代码删掉，而是让两套实现并存**。没有 MySQL 时仍然能演示
集合、迭代器、去重；装了 MySQL 再切换过去。

## 2. 分层变化：面向接口编程

原来 `WrongBookService` 里直接 `new WrongBookRepository()`。现在把仓库抽成接口：

```java
public interface WrongBookRepository {
    WrongBookItem save(WrongBookItem item);
    List<WrongBookItem> findAll();
    Optional<WrongBookItem> findById(long id);
    boolean deleteById(long id);
    int count();
    Map<String, Integer> countBySubject();
}
```

两个实现：

- [InMemoryWrongBookRepository.java](../src/main/java/com/zry/wrongbook/repository/InMemoryWrongBookRepository.java)
  把原来的 `ArrayList` 逻辑搬过来；
- [JdbcWrongBookRepository.java](../src/main/java/com/zry/wrongbook/repository/JdbcWrongBookRepository.java)
  每个方法对应一条 SQL。

service 通过构造方法接收接口：

```java
public WrongBookService(WrongBookRepository repository) {
    this.repository = repository;
}
```

入口根据参数决定注入哪一个：

```java
if (useJdbc) {
    repository = new JdbcWrongBookRepository(DbConfig.load());
} else {
    repository = new InMemoryWrongBookRepository();
}
```

对应代码在 [WrongBookApp.java:44](../src/main/java/com/zry/wrongbook/ui/WrongBookApp.java#L44-L79)。
这样 service 的空值校验和增删查入口只写一遍，ui 的菜单也只写一遍。

## 3. 数据库配置：不要把密码提交到 Git

[DbConfig.java](../src/main/java/com/zry/wrongbook/jdbc/DbConfig.java) 按下面的顺序取值：

1. 环境变量：`WRONGBOOK_DB_URL`、`WRONGBOOK_DB_USER`、`WRONGBOOK_DB_PASSWORD`；
2. JVM 参数：`-Dwrongbook.db.url=...`、`-Dwrongbook.db.user=...`；
3. `config.properties`，默认在工作目录；也可以用
   `-Dwrongbook.config=/绝对路径/config.properties` 指定；
4. 默认地址/用户名：`127.0.0.1:3306/wrongbook`、`root`。密码没有默认值，必须显式配置。

模板是 [config.properties.example](../config.properties.example)，复制后修改：

```powershell
Copy-Item config.properties.example config.properties
notepad config.properties
```

`config.properties` 已在 `.gitignore` 里，真实密码不会被提交。密码允许为空字符串，
所以配置读取对密码单独用了“只判断 null”的逻辑；但完全没有配置密码时会直接报错，
不会偷偷使用某个默认密码。

## 4. JDBC 仓库的四个关键点

### 4.1 新增：用 `RETURN_GENERATED_KEYS` 拿回自增编号

内存版可以自己发号，数据库版的编号由 `AUTO_INCREMENT` 生成。插入时告诉驱动
“把生成的键带回来”，插入后再写回实体：

```java
try (Connection conn = config.openConnection();
     PreparedStatement ps = conn.prepareStatement(INSERT_SQL,
             Statement.RETURN_GENERATED_KEYS)) {
    ps.setString(1, item.getSubject());
    // ...
    ps.executeUpdate();

    try (ResultSet keys = ps.getGeneratedKeys()) {
        keys.next();
        item.setId(keys.getLong(1));
    }
}
```

完整代码在 [JdbcWrongBookRepository.java:71](../src/main/java/com/zry/wrongbook/repository/JdbcWrongBookRepository.java#L71-L100)。

### 4.2 查询：`ResultSet` → 实体

`findAll` / `findById` 都只做三件事：执行 SQL、游标下移、把当前行转成
`WrongBookItem`。转换集中在一个 `mapRow` 方法里，列名和实体字段一一对应：

```java
private WrongBookItem mapRow(ResultSet rs) throws SQLException {
    WrongBookItem item = new WrongBookItem();
    item.setId(rs.getLong("id"));
    item.setSubject(rs.getString("subject"));
    item.setQuestion(rs.getString("question"));
    item.setAnswer(rs.getString("answer"));
    item.setWrongCount(rs.getInt("wrong_count"));
    return item;
}
```

见 [JdbcWrongBookRepository.java:175](../src/main/java/com/zry/wrongbook/repository/JdbcWrongBookRepository.java#L175-L184)。

### 4.3 统计：把累加交给 SQL

内存版要自己遍历：

```java
for (WrongBookItem item : items) {
    result.merge(item.getSubject(), 1, Integer::sum);
}
```

数据库版直接用聚合：

```sql
SELECT subject, COUNT(*) AS total
FROM wrong_book
GROUP BY subject
ORDER BY MIN(id)
```

`ORDER BY MIN(id)` 是为了让统计结果按科目第一次出现的位置排列，和内存版的
`LinkedHashMap` 顺序一致。见
[JdbcWrongBookRepository.java:158](../src/main/java/com/zry/wrongbook/repository/JdbcWrongBookRepository.java#L158-L173)。

### 4.4 删除与异常：受检异常收口成运行时异常

JDBC 的 `SQLException` 是受检异常。如果让每个 repository 方法都往外抛，
ui 层每个菜单分支都要写 `try/catch`。这里统一包成
[WrongBookDataException](../src/main/java/com/zry/wrongbook/repository/WrongBookDataException.java)：

```java
catch (SQLException e) {
    throw new WrongBookDataException("删除错题失败：" + e.getMessage(), e);
}
```

入口只捕获这一种异常，打印“数据库操作失败”后继续显示菜单；连接失败则在启动时
直接提示检查 MySQL、库表和配置。所有连接、语句、结果集都用
try-with-resources，方法结束自动关闭。

## 5. 怎么运行

在 `D:\code\wrongbook\wrongbook` 下：

```powershell
# 1. 建库建表（只需一次；会插入一条“数学”示例）
mysql -u root -p --default-character-set=utf8mb4 -e "source sql/wrongbook.sql"

# 2. 构建
.\mvnw.cmd -q clean package

# 3. 内存版（临时，不保存）
java -jar target/wrongbook-0.2.0.jar --memory

# 4. MySQL 版（默认；驱动不在 jar 里，要一起放进 classpath）
$connector = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"
java -cp "target/wrongbook-0.2.0.jar;$connector" com.zry.wrongbook.ui.WrongBookApp
```

只想验证仓库和数据库是否通，可以跑自测类：

```powershell
java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.JdbcRepositoryDemo
```

它会插入一条“联调测试”数据，查询、统计后在 `finally` 里删除，不会留下垃圾数据。

## 6. 实际运行结果

> 编号由 `AUTO_INCREMENT` 生成，删掉的号不会复用，所以每次运行看到的编号可能不同；
> 下面的 7、6 只是其中一次运行的记录。

自测类：

```text
连接：root@jdbc:mysql://127.0.0.1:3306/wrongbook?...
测试前总数：1
新增成功，数据库分配编号：7
按编号查询：[7] 联调测试 | 题目：JDBC 仓库自测 1795682067981 | 答案：临时数据，验证后删除 | 做错 1 次
测试后总数：2
按科目统计：{数学=1, 联调测试=1}
清理测试数据：已删除
清理后总数：1
```

控制台 MySQL 模式（第一次录入后退出，第二次启动仍能查到，说明数据真的落库了）：

```text
欢迎使用错题本（分层结构示例）
当前数据源：MySQL（wrongbook.wrong_book）
现有错题：1 条
...
请选择：科目（如 数学）：题目：正确答案：录入成功：[6] 英语 | 题目：JDBC 菜单联调临时数据 | 答案：books | 做错 1 次
```

第二次启动：

```text
欢迎使用错题本（分层结构示例）
当前数据源：MySQL（wrongbook.wrong_book）
现有错题：2 条
...
请选择：编号：找到：[6] 英语 | 题目：JDBC 菜单联调临时数据 | 答案：books | 做错 1 次
```

删除后回到 1 条，库里只剩最初的“数学”示例。完整输出见
[step3-run-output.txt](step3-run-output.txt)。

## 7. 常见错误

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `No suitable driver found` | 驱动 jar 不在 classpath | 按上面的 `$connector` 把 `mysql-connector-j-8.4.0.jar` 加进去 |
| `Access denied for user 'root'` | 密码不对 | 改 `config.properties` 的 `db.password`，或设 `WRONGBOOK_DB_PASSWORD` |
| `Unknown database 'wrongbook'` | 没建库 | 执行 `sql/wrongbook.sql` 的前半段 |
| `Table 'wrongbook.wrong_book' doesn't exist` | 没建表 | 执行完整的 `sql/wrongbook.sql` |
| `MySQL Error (1046): No database selected` | SQL 会话没有默认库，表名又没写全 | 先执行 `USE wrongbook;`，或直接写 `TRUNCATE TABLE wrongbook.wrong_book;` |
| `Public Key Retrieval is not allowed` | MySQL 8 的认证方式 | URL 保留 `allowPublicKeyRetrieval=true` |
| `The server time zone value ...` | 时区不一致 | URL 保留 `serverTimezone=Asia/Shanghai` |
| 控制台中文乱码 | 终端代码页和 Java 输出编码不一致 | 先 `chcp` 看代码页；`WrongBookApp` 会自动选，必要时用 `-Dwrongbook.console.encoding=GBK` 或 `UTF-8` 强制指定 |
| `Communications link failure` | MySQL 没启动 / 端口不对 | 确认服务在跑，`127.0.0.1:3306` 可连 |

## 8. 自查

| 检查项 | 结论 |
| --- | --- |
| 内存版还能不能跑 | 能，加 `--memory` 就是内存版 |
| 数据库版怎么切 | 默认就是数据库版，其余菜单完全一样 |
| 编号谁生成 | MySQL `AUTO_INCREMENT`，插入后用 `getGeneratedKeys` 回填 |
| SQL 有没有拼接 | 没有，全部 `PreparedStatement` + `?` |
| 连接会不会泄漏 | 全部 try-with-resources，自动关闭 |
| 进程重启数据还在吗 | 在，第二次启动仍是 2 条 |
| 测试数据清了吗 | 清了，删除后总数回到 1 |
| 出错会不会崩 | 不会，`WrongBookDataException` 在 ui 层转成提示 |

## 9. 下一步可以做什么

- **修改错题**：加 `UPDATE wrong_book SET ... WHERE id = ?`，菜单加“修改”；
- **做错次数 +1**：`UPDATE wrong_book SET wrong_count = wrong_count + 1 WHERE id = ?`；
- **事务**：一次操作涉及多条 SQL 时，用 `setAutoCommit(false)` + `commit/rollback`；
- **连接池**：现在每次操作新建连接，生产环境可换 HikariCP；
- **分页 / 搜索**：`LIMIT ? OFFSET ?`、`WHERE question LIKE ?`，练习更多 SQL。
