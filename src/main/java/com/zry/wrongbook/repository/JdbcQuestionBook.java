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

    /** 与 wrong_book 表字段长度保持一致 */
    private static final int MAX_TAG_LENGTH = 50;
    private static final int MAX_CONTENT_LENGTH = 500;
    private static final int MAX_ANSWER_LENGTH = 500;

    private final DbConfig config;

    /** 使用环境变量 / JVM 参数 / config.properties 创建数据库配置。 */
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
     * @throws IllegalArgumentException 标签、题目或答案为空，或超过字段长度
     * @throws WrongBookDataException   数据库操作失败（中文提示，保留原始异常）
     */
    public Question add(String tag, String content, String answer) {
        if (isBlank(tag) || isBlank(content) || isBlank(answer)) {
            throw new IllegalArgumentException("标签、题目、答案都不能为空");
        }

        String trimmedTag = tag.trim();
        String trimmedContent = content.trim();
        String trimmedAnswer = answer.trim();

        validateLength(trimmedTag, MAX_TAG_LENGTH, "标签");
        validateLength(trimmedContent, MAX_CONTENT_LENGTH, "题目");
        validateLength(trimmedAnswer, MAX_ANSWER_LENGTH, "答案");

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(
                     INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, trimmedTag);
            ps.setString(2, trimmedContent);
            ps.setString(3, trimmedAnswer);
            ps.setInt(4, 1); // 第一次录入，做错次数为 1

            int affected = ps.executeUpdate();
            if (affected != 1) {
                throw new WrongBookDataException("新增错题失败：影响行数为 " + affected);
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new WrongBookDataException("新增错题失败：数据库没有返回自增编号");
                }
                return new Question(
                        keys.getLong(1),
                        trimmedTag,
                        trimmedContent,
                        trimmedAnswer);
            }
        } catch (SQLException e) {
            throw databaseError("新增错题失败", e);
        }
    }

    /**
     * 按编号删除错题。
     *
     * @return true 表示确实删掉了一行；false 表示该编号不存在
     * @throws WrongBookDataException 数据库操作失败（中文提示，保留原始异常）
     */
    public boolean removeById(long id) {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_BY_ID_SQL)) {

            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw databaseError("按编号删除错题失败", e);
        }
    }

    /**
     * 统计某个标签下的错题数量。
     *
     * @param tag 标签，对应数据库的 subject 列
     * @return 条数
     * @throws IllegalArgumentException 标签为 null 或空白
     * @throws WrongBookDataException   数据库操作失败（中文提示，保留原始异常）
     */
    public int countByTag(String tag) {
        if (isBlank(tag)) {
            throw new IllegalArgumentException("标签不能为空");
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
            throw databaseError("按标签统计错题失败", e);
        }
    }

    /**
     * 不带条件地统计全部标签，结果按标签字典序排列。
     *
     * <p>这是 {@link QuestionBook#countByTag()} 的 JDBC 版重载：
     * SQL 用 GROUP BY 分组计数，Java 侧再用 TreeMap 排序。</p>
     *
     * @throws WrongBookDataException 数据库操作失败（中文提示，保留原始异常）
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
            throw databaseError("按标签统计错题失败", e);
        }
    }

    /** 按字段长度校验，长度按 Unicode 码点计算，中文和 emoji 都算一个字符。 */
    private void validateLength(String value, int maxLength, String fieldName) {
        int length = value.codePointCount(0, value.length());
        if (length > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + "不能超过 " + maxLength + " 个字符");
        }
    }

    /**
     * 统一包装数据库异常：给用户看中文原因，把原始 SQLException 留在 cause 里。
     */
    private WrongBookDataException databaseError(String action, SQLException e) {
        return new WrongBookDataException(action + "：" + friendlyMessage(e), e);
    }

    /** 把常见 MySQL 错误翻译成用户能看懂的中文。 */
    private String friendlyMessage(SQLException e) {
        int errorCode = e.getErrorCode();
        if (errorCode == 1045) {
            return "用户名或密码错误";
        }
        if (errorCode == 1049) {
            return "数据库不存在，请先执行 sql/wrongbook.sql";
        }
        if (errorCode == 1146) {
            return "数据表不存在，请先执行 sql/wrongbook.sql";
        }
        if (errorCode == 1406) {
            return "内容超过字段长度限制";
        }
        if (errorCode == 1062) {
            return "数据重复";
        }
        if (e.getSQLState() != null && e.getSQLState().startsWith("08")) {
            return "无法连接数据库，请检查 MySQL 是否启动";
        }
        return "数据库操作失败，请检查连接或稍后重试";
    }

    /** 判断字符串是否为 null 或只有空白字符。 */
    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
