package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.jdbc.DbConfig;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * MySQL 版错题仓库。
 *
 * <p>和内存版实现同一个 {@link WrongBookRepository} 接口，
 * 所以 service / ui 不需要知道数据到底存在哪里。</p>
 *
 * <p>所有 SQL 都用 {@link PreparedStatement} + {@code ?} 占位符，
 * 既不用自己拼引号，也能防止 SQL 注入。</p>
 */
public class JdbcWrongBookRepository implements WrongBookRepository {

    private static final String INSERT_SQL =
            "INSERT INTO wrong_book (subject, question, answer, wrong_count) VALUES (?, ?, ?, ?)";

    private static final String FIND_ALL_SQL =
            "SELECT id, subject, question, answer, wrong_count FROM wrong_book ORDER BY id";

    private static final String FIND_BY_ID_SQL =
            "SELECT id, subject, question, answer, wrong_count FROM wrong_book WHERE id = ?";

    private static final String DELETE_SQL =
            "DELETE FROM wrong_book WHERE id = ?";

    private static final String COUNT_SQL =
            "SELECT COUNT(*) FROM wrong_book";

    /** ORDER BY MIN(id) 让统计结果按科目第一次出现的位置排列，和内存版一致 */
    private static final String COUNT_BY_SUBJECT_SQL =
            "SELECT subject, COUNT(*) AS total FROM wrong_book GROUP BY subject ORDER BY MIN(id)";

    private final DbConfig config;

    public JdbcWrongBookRepository(DbConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("数据库配置不能为空");
        }
        this.config = config;
        ping();
    }

    /** 启动时先连一次，连不上就立刻给出明确提示，而不是等用户点菜单才报错。 */
    private void ping() {
        try (Connection conn = config.openConnection()) {
            // 能拿到连接且连接有效，说明地址、账号、密码都对了
            if (!conn.isValid(5)) {
                throw new WrongBookDataException("数据库连接无效：" + config.describe());
            }
        } catch (SQLException e) {
            throw new WrongBookDataException(
                    "连接数据库失败（" + config.describe() + "），请检查 MySQL 是否启动、"
                            + "库和表是否已创建：" + e.getMessage(), e);
        }
    }

    @Override
    public WrongBookItem save(WrongBookItem item) {
        if (item == null) {
            throw new IllegalArgumentException("错题不能为空");
        }

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, item.getSubject());
            ps.setString(2, item.getQuestion());
            ps.setString(3, item.getAnswer());
            ps.setInt(4, item.getWrongCount());

            int affected = ps.executeUpdate();
            if (affected != 1) {
                throw new WrongBookDataException("新增错题失败：影响行数为 " + affected);
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new WrongBookDataException("新增错题失败：数据库没有返回自增编号");
                }
                item.setId(keys.getLong(1));
            }
            return item;
        } catch (SQLException e) {
            throw new WrongBookDataException("新增错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public List<WrongBookItem> findAll() {
        List<WrongBookItem> items = new ArrayList<>();

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                items.add(mapRow(rs));
            }
            return items;
        } catch (SQLException e) {
            throw new WrongBookDataException("查询全部错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Optional<WrongBookItem> findById(long id) {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(FIND_BY_ID_SQL)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new WrongBookDataException("按编号查询失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteById(long id) {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(DELETE_SQL)) {

            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new WrongBookDataException("删除错题失败：" + e.getMessage(), e);
        }
    }

    @Override
    public int count() {
        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_SQL);
             ResultSet rs = ps.executeQuery()) {

            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw new WrongBookDataException("统计错题总数失败：" + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Integer> countBySubject() {
        Map<String, Integer> result = new LinkedHashMap<>();

        try (Connection conn = config.openConnection();
             PreparedStatement ps = conn.prepareStatement(COUNT_BY_SUBJECT_SQL);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.put(rs.getString("subject"), rs.getInt("total"));
            }
            return result;
        } catch (SQLException e) {
            throw new WrongBookDataException("按科目统计失败：" + e.getMessage(), e);
        }
    }

    /** 把结果集当前行转换成一个实体对象。 */
    private WrongBookItem mapRow(ResultSet rs) throws SQLException {
        WrongBookItem item = new WrongBookItem();
        item.setId(rs.getLong("id"));
        item.setSubject(rs.getString("subject"));
        item.setQuestion(rs.getString("question"));
        item.setAnswer(rs.getString("answer"));
        item.setWrongCount(rs.getInt("wrong_count"));
        return item;
    }
}
