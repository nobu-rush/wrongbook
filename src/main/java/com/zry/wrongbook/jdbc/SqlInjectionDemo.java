package com.zry.wrongbook.jdbc;

import com.zry.wrongbook.util.ConsoleEncoding;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * SQL 注入演示（仅用于教学，查询只读，不会修改数据）。
 *
 * <p>同一个“按科目查询”分别用两种写法执行：</p>
 * <ol>
 *   <li>字符串拼接 + {@link Statement}：输入会变成 SQL 结构的一部分；</li>
 *   <li>{@link PreparedStatement} + {@code ?}：输入只当普通字符串。</li>
 * </ol>
 *
 * <p>演示使用两组输入：</p>
 * <ul>
 *   <li>正常输入：{@code 数学}</li>
 *   <li>注入输入：{@code 数学' OR '1'='1}</li>
 * </ul>
 *
 * <p>三行演示数据写在 SQL 的内联派生表里，不依赖、也不会修改真实的
 * {@code wrong_book} 表。</p>
 *
 * <p>运行方式（在项目根目录，PowerShell）：</p>
 * <pre>
 * $connector = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"
 * java -cp "target/classes;$connector" com.zry.wrongbook.jdbc.SqlInjectionDemo
 * </pre>
 */
public class SqlInjectionDemo {

    /**
     * 演示数据用内联派生表，不读取、也不修改真实的 wrong_book 表。
     * 这样无论本地数据被清空还是改过，演示结果都固定。
     */
    private static final String DEMO_ROWS =
            "(SELECT 1 AS id, '数学' AS subject, '3 的平方是多少？' AS question, '9' AS answer, 1 AS wrong_count"
                    + " UNION ALL SELECT 2, '英语', 'apple 的中文意思？', '苹果', 1"
                    + " UNION ALL SELECT 3, 'Java', 'int 占几个字节？', '4', 1) AS wrong_book";

    /** 只查询，不执行 UPDATE / DELETE / DROP，避免演示代码破坏数据。 */
    private static final String SELECT_PREFIX =
            "SELECT id, subject, question, answer, wrong_count FROM " + DEMO_ROWS + " WHERE subject = ";

    private static final String SELECT_SUFFIX = " ORDER BY id LIMIT 20";

    public static void main(String[] args) {
        // 让 Windows 控制台 / VS Code 终端的中文输出不乱码
        ConsoleEncoding.configureStreams();

        DbConfig config = DbConfig.load();

        // 也允许通过命令行传入两个输入：第一个正常值，第二个注入值
        String normalInput = args.length > 0 ? args[0] : "数学";
        String attackInput = args.length > 1 ? args[1] : "数学' OR '1'='1";

        System.out.println("========== 1. 字符串拼接：正常输入 ==========");
        System.out.println("输入：" + normalInput);
        runVulnerable(config, normalInput);

        System.out.println();
        System.out.println("========== 2. 字符串拼接：注入输入 ==========");
        System.out.println("输入：" + attackInput);
        runVulnerable(config, attackInput);

        System.out.println();
        System.out.println("========== 3. PreparedStatement：正常输入 ==========");
        System.out.println("输入：" + normalInput);
        runPrepared(config, normalInput);

        System.out.println();
        System.out.println("========== 4. PreparedStatement：注入输入 ==========");
        System.out.println("输入：" + attackInput);
        runPrepared(config, attackInput);
    }

    /**
     * 错误写法：把用户输入直接拼进 SQL。
     *
     * <p>仅用于教学。生产代码千万不要这样写。</p>
     */
    private static void runVulnerable(DbConfig config, String input) {
        String sql = SELECT_PREFIX + "'" + input + "'" + SELECT_SUFFIX;
        System.out.println("实际 SQL：" + sql);

        try (Connection conn = config.openConnection();
             Statement statement = conn.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {

            printRows(rs);
        } catch (SQLException e) {
            throw new RuntimeException("字符串拼接查询失败：" + e.getMessage(), e);
        }
    }

    /** 正确写法：SQL 结构固定，用户输入只通过 ? 绑定。 */
    private static void runPrepared(DbConfig config, String input) {
        String sql = SELECT_PREFIX + "?" + SELECT_SUFFIX;
        System.out.println("实际 SQL：" + sql);
        System.out.println("绑定参数：1 = " + input);

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, input);

            try (ResultSet rs = ps.executeQuery()) {
                printRows(rs);
            }
        } catch (SQLException e) {
            throw new RuntimeException("PreparedStatement 查询失败：" + e.getMessage(), e);
        }
    }

    /** 打印结果集，并统计返回了多少行。 */
    private static void printRows(ResultSet rs) throws SQLException {
        int count = 0;
        while (rs.next()) {
            count++;
            System.out.printf("  [%d] %s | %s | 答案：%s | 错 %d 次%n",
                    rs.getLong("id"),
                    rs.getString("subject"),
                    rs.getString("question"),
                    rs.getString("answer"),
                    rs.getInt("wrong_count"));
        }
        System.out.println("返回行数：" + count);
    }
}
