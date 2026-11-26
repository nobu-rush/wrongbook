package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.jdbc.DbConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.TreeMap;

/**
 * Question 的 JDBC 版仓库，对应 MySQL 的 wrong_book 表。
 *
 * <p>字段映射：</p>
 * <ul>
 *   <li>{@code Question.tag}      → {@code wrong_book.subject}</li>
 *   <li>{@code Question.content}  → {@code wrong_book.question}</li>
 *   <li>{@code Question.answer}   → {@code wrong_book.answer}</li>
 *   <li>{@code Question.wrongCount} → {@code wrong_book.wrong_count}</li>
 * </ul>
 *
 * <p>下面这些方法都使用 {@link PreparedStatement} 的 {@code ?} 占位符，
 * 不拼接 SQL；所有 {@link SQLException} 都包成带中文提示的
 * {@link RuntimeException}，调用方不用逐层处理受检异常。</p>
 */
public class JdbcQuestionBook {

    private static final String INSERT_SQL =
            "INSERT INTO wrong_book (subject, question, answer, wrong_count) VALUES (?, ?, ?, ?)";

    private static final String DELETE_BY_ID_SQL =
            "DELETE FROM wrong_book WHERE id = ?";

    private static final String COUNT_BY_TAG_SQL =
            "SELECT COUNT(*) FROM wrong_book WHERE subject = ?";

    /** 不带条件时，按标签分组统计全部标签。 */
    private static final String COUNT_ALL_TAGS_SQL =
            "SELECT subject, COUNT(*) AS total FROM wrong_book GROUP BY subject";

    private final DbConfig config;

    /** 使用环境变量 / config.properties / 默认值创建数据库配置。 */
    public JdbcQuestionBook() {
        this(DbConfig.load());
    }

    /** 允许测试或上层传入自定义配置。 */
    public JdbcQuestionBook(DbConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("数据库配置不能为空");
        }
        this.config = config;
    }

    /**
     * 新增一道错题，返回带数据库自增编号的 Question。
     *
     * <p>编号由 MySQL 的 AUTO_INCREMENT 生成；插入完成后通过
     * {@link Statement#RETURN_GENERATED_KEYS} 把编号读回来，写进返回对象。</p>
     *
     * @throws IllegalArgumentException 标签、题目或答案为空
     * @throws RuntimeException         数据库操作失败（中文提示，保留原始异常）
     */
    public Question add(String tag, String content, String answer) {
        if (isBlank(tag) || isBlank(content) || isBlank(answer)) {
            throw new IllegalArgumentException("标签、题目、答案都不能为空");
        }

        String trimmedTag = tag.trim();
        String trimmedContent = content.trim();
        String trimmedAnswer = answer.trim();

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, trimmedTag);
            ps.setString(2, trimmedContent);
            ps.setString(3, trimmedAnswer);
            ps.setInt(4, 1); // 第一次录入，做错次数为 1

            int affected = ps.executeUpdate();
            if (affected != 1) {
                throw new RuntimeException("新增错题失败：影响行数为 " + affected);
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new RuntimeException("新增错题失败：数据库没有返回自增编号");
                }
                return new Question(
                        keys.getLong(1),
                        trimmedTag,
                        trimmedContent,
                        trimmedAnswer);
            }
        } catch (SQLException e) {
            throw new RuntimeException("新增错题失败：" + e.getMessage(), e);
        }
    }

    /**
     * 按编号删除错题。
     *
     * @return true 表示确实删掉了一行；false 表示该编号不存在
     * @throws RuntimeException 数据库操作失败（中文提示，保留原始异常）
     */
    public boolean removeById(long id) {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_SQL)) {

            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("按编号删除错题失败：" + e.getMessage(), e);
        }
    }

    /**
     * 统计某个标签下的错题数量。
     *
     * @param tag 标签，对应数据库的 subject 列
     * @return 条数；tag 为 null 或空白时返回 0
     * @throws RuntimeException 数据库操作失败（中文提示，保留原始异常）
     */
    public int countByTag(String tag) {
        if (isBlank(tag)) {
            return 0;
        }

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_BY_TAG_SQL)) {

            ps.setString(1, tag.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return 0;
                }
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("按标签统计错题失败：" + e.getMessage(), e);
        }
    }

    /**
     * 不带条件地统计全部标签，结果按标签字典序排列。
     *
     * <p>这是 {@link QuestionBook#countByTag()} 的 JDBC 版重载：
     * SQL 用 GROUP BY 分组计数，Java 侧再用 TreeMap 排序。</p>
     *
     * @throws RuntimeException 数据库操作失败（中文提示，保留原始异常）
     */
    public TreeMap<String, Integer> countByTag() {
        TreeMap<String, Integer> counts = new TreeMap<>();

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_ALL_TAGS_SQL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                counts.put(rs.getString("subject"), rs.getInt("total"));
            }
            return counts;
        } catch (SQLException e) {
            throw new RuntimeException("按标签统计错题失败：" + e.getMessage(), e);
        }
    }

    /** 判断字符串是否为 null 或只有空白字符。 */
    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
