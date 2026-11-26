package com.zry.wrongbook.jdbc;                                  // 声明包：文件要放在 src/main/java/com/zry/wrongbook/jdbc/ 下

import java.sql.Connection;                                      // 导入连接接口，代表一条数据库连接
import java.sql.PreparedStatement;                               // 导入预编译语句，用 ? 占位符传参
import java.sql.ResultSet;                                       // 导入结果集，存放 SELECT 返回的数据行
import java.sql.SQLException;                                    // 导入 JDBC 统一异常类型

public class JdbcQueryDemo {                                     // 类名和文件名保持一致

    public static void main(String[] args) {                     // 程序入口
        // 连接地址、用户名、密码统一从 DbConfig 读取（环境变量 / JVM 参数 / config.properties）
        DbConfig config = DbConfig.load();

        String sql = "SELECT id, subject, question, answer, wrong_count "  // SQL 前半段：要查询的列
                + "FROM wrong_book WHERE subject = ? ORDER BY id";         // 表名、条件、排序；? 是占位符

        try (Connection conn = config.openConnection();                           // 建立连接，try 结束自动关闭
             PreparedStatement ps = conn.prepareStatement(sql)) {                  // 预编译 SQL，try 结束自动关闭

            ps.setString(1, "数学");                                             // 把第 1 个 ? 替换成“数学”

            try (ResultSet rs = ps.executeQuery()) {                             // 执行查询，结果集自动关闭
                while (rs.next()) {                                              // 游标下移一行，有数据返回 true
                    long id = rs.getLong("id");                                  // 读取 id 列，BIGINT 对应 long
                    String subject = rs.getString("subject");                    // 读取 subject 列
                    String question = rs.getString("question");                  // 读取 question 列
                    String answer = rs.getString("answer");                      // 读取 answer 列
                    int wrongCount = rs.getInt("wrong_count");                   // 读取 wrong_count 列，INT 对应 int

                    System.out.printf("%d | %s | %s | %s | 错 %d 次%n",          // 按格式输出一行
                            id, subject, question, answer, wrongCount);          // 依次填入占位符
                }                                                                // while 结束
            }                                                                    // ResultSet 关闭
        } catch (SQLException e) {                                               // 捕获连接或查询异常
            e.printStackTrace();                                                 // 打印异常栈，方便定位问题
        }                                                                        // try/catch 结束
    }                                                                            // main 方法结束
}                                                                                // 类结束                                                     // 类结束
