# SQL 注入演示：字符串拼接 vs PreparedStatement

> 仅用于本地教学。演示代码只执行 `SELECT`，不执行 `UPDATE / DELETE / DROP`，
> 也不会读取或修改真实的 `wrong_book` 表。生产环境不要复制“字符串拼接”的写法。

完整代码：[SqlInjectionDemo.java](../src/main/java/com/zry/wrongbook/jdbc/SqlInjectionDemo.java)

## 1. 演示数据

为了让结果稳定，演示 SQL 用一个内联派生表造了 3 行数据：

```sql
(SELECT 1 AS id, '数学' AS subject, '3 的平方是多少？' AS question, '9' AS answer, 1 AS wrong_count
 UNION ALL SELECT 2, '英语', 'apple 的中文意思？', '苹果', 1
 UNION ALL SELECT 3, 'Java', 'int 占几个字节？', '4', 1) AS wrong_book
```

所以不需要先往真实表里插数据，也不会破坏现有错题。

## 2. 运行

在项目根目录执行：

```powershell
$connector = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"
java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.SqlInjectionDemo
```

代码里的 `ConsoleEncoding` 会自动匹配终端编码，一般不需要再加
`-Dstdout.encoding=UTF-8`。

也可以自己传两个输入：

```powershell
java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.SqlInjectionDemo "数学" "数学' OR '1'='1"
```

第一个参数是正常输入，第二个是注入输入。

## 3. 两组输入

### 输入 1：正常值

```text
数学
```

### 输入 2：注入值

```text
数学' OR '1'='1
```

它会把原来的条件：

```sql
WHERE subject = '数学'
```

改造成：

```sql
WHERE subject = '数学' OR '1'='1'
```

`'1'='1'` 永远为真，所以 `WHERE` 对整个表都成立。

## 4. 实际输出（节选）

### 字符串拼接 + 正常输入

```text
实际 SQL：... WHERE subject = '数学' ORDER BY id LIMIT 20
  [1] 数学 | 3 的平方是多少？ | 答案：9 | 错 1 次
返回行数：1
```

### 字符串拼接 + 注入输入

```text
输入：数学' OR '1'='1
实际 SQL：... WHERE subject = '数学' OR '1'='1' ORDER BY id LIMIT 20
  [1] 数学 | 3 的平方是多少？ | 答案：9 | 错 1 次
  [2] 英语 | apple 的中文意思？ | 答案：苹果 | 错 1 次
  [3] Java | int 占几个字节？ | 答案：4 | 错 1 次
返回行数：3
```

本来只想查“数学”，结果整个表的数据都被查出来了。

### PreparedStatement + 正常输入

```text
实际 SQL：... WHERE subject = ? ORDER BY id LIMIT 20
绑定参数：1 = 数学
  [1] 数学 | 3 的平方是多少？ | 答案：9 | 错 1 次
返回行数：1
```

### PreparedStatement + 注入输入

```text
实际 SQL：... WHERE subject = ? ORDER BY id LIMIT 20
绑定参数：1 = 数学' OR '1'='1
返回行数：0
```

`?` 只接收一个**字符串值**，整个 `数学' OR '1'='1` 被当成科目名去比较，
不会变成 `OR` 条件。数据库里没有这个科目，所以返回 0 行。

## 5. 两种输入分别会造成什么后果

| 输入 | 字符串拼接的后果 | PreparedStatement 的后果 |
| --- | --- | --- |
| `数学` | 正常返回“数学”的记录 | 正常返回“数学”的记录 |
| `数学' OR '1'='1` | `WHERE` 恒真，返回全表数据，造成数据泄露 | 被当成普通字符串，返回 0 行 |

更危险的地方在于：同样的拼接如果出现在别的 SQL 里，后果会放大。

- **登录绕过**：`WHERE username='...' AND password='...'` 被注入成恒真条件，可能直接登录；
- **批量修改**：`UPDATE ... WHERE id = '<输入>'` 被注入 `OR '1'='1'`，可能改掉全表；
- **批量删除**：`DELETE ... WHERE id = '<输入>'` 同样可能删掉全表；
- **UNION 注入**：攻击者可以拼接 `UNION SELECT` 读取其他表的数据；
- **堆叠语句**：如果 JDBC 连接开启了多语句执行（例如 `allowMultiQueries=true`），
  攻击者甚至可能追加 `DROP TABLE` 等语句。

演示只用了 `SELECT`，并且加了 `LIMIT 20`，所以不会破坏数据；但真实系统不能依赖
“只查不写”来保证安全。

## 6. PreparedStatement 修复版

核心是把 SQL 结构固定，用户输入只通过 `?` 绑定：

```java
String sql = "SELECT id, subject, question, answer, wrong_count "
        + "FROM wrong_book WHERE subject = ? ORDER BY id LIMIT 20";

try (Connection conn = config.openConnection();
     PreparedStatement ps = conn.prepareStatement(sql)) {

    ps.setString(1, input);

    try (ResultSet rs = ps.executeQuery()) {
        // 处理结果
    }
}
```

对比错误写法：

```java
// 危险：输入直接变成 SQL 的一部分
String sql = "SELECT ... WHERE subject = '" + input + "'";
Statement statement = conn.createStatement();
statement.executeQuery(sql);
```

正确写法不再需要自己拼引号，也不需要用 `String.replace("'", "''")` 这种手工转义；
参数绑定由 JDBC 驱动完成。

## 7. 还要注意

- `PreparedStatement` 保护的是**值**，不是表名、列名、`ORDER BY` 字段等 SQL 标识符。
  这些必须用白名单校验，不能直接把用户输入拼进去。
- 给应用使用的数据库账号只授予必要权限，不要用 `root` 跑生产业务；
- 不要把完整 SQL 和异常堆栈直接返回给前端；
- 输入校验要做，但它是补充手段，不能替代参数绑定。

一句话总结：**SQL 结构用固定模板，用户数据一律走 `?`。**
