package com.zry.wrongbook.jdbc;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 数据库连接配置。
 *
 * <p>读取顺序（前面的优先）：</p>
 * <ol>
 *   <li>环境变量：{@code WRONGBOOK_DB_URL}、{@code WRONGBOOK_DB_USER}、{@code WRONGBOOK_DB_PASSWORD}；</li>
 *   <li>JVM 参数：{@code -Dwrongbook.db.url=...} 等；</li>
 *   <li>项目根目录下的 {@code config.properties}（已加入 .gitignore，不提交密码）；</li>
 *   <li>本机默认值：127.0.0.1:3306/wrongbook、root、123456。</li>
 * </ol>
 *
 * <p>推荐把账号密码写进 {@code config.properties}，不要把真实密码提交到 Git。
 * 仓库里只提交一份 {@code config.properties.example} 作为模板。</p>
 */
public final class DbConfig {

    /** 默认连接地址：本机 3306 端口的 wrongbook 库 */
    private static final String DEFAULT_URL = "jdbc:mysql://127.0.0.1:3306/wrongbook"
            + "?useSSL=false"
            + "&allowPublicKeyRetrieval=true"
            + "&serverTimezone=Asia/Shanghai"
            + "&characterEncoding=UTF-8";

    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "123456";

    /** 配置文件名，放在项目根目录（执行 java 命令时的工作目录） */
    private static final String CONFIG_FILE = "config.properties";

    private final String url;
    private final String user;
    private final String password;

    public DbConfig(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** 按“环境变量 → JVM 参数 → config.properties → 默认值”的顺序加载配置。 */
    public static DbConfig load() {
        Properties fileProperties = readConfigFile();

        String url = firstNonBlank(
                System.getenv("WRONGBOOK_DB_URL"),
                System.getProperty("wrongbook.db.url"),
                fileProperties.getProperty("db.url"),
                DEFAULT_URL);

        String user = firstNonBlank(
                System.getenv("WRONGBOOK_DB_USER"),
                System.getProperty("wrongbook.db.user"),
                fileProperties.getProperty("db.user"),
                DEFAULT_USER);

        // 密码允许为空字符串，所以单独处理：只有“完全没配置”时才用默认值
        String password = firstNonNull(
                System.getenv("WRONGBOOK_DB_PASSWORD"),
                System.getProperty("wrongbook.db.password"),
                fileProperties.getProperty("db.password"),
                DEFAULT_PASSWORD);

        return new DbConfig(url, user, password);
    }

    /** 建立一条新连接；调用方用 try-with-resources 负责关闭。 */
    public Connection openConnection() throws SQLException {
        // 连不上时最多等 5 秒，避免控制台一直卡住
        DriverManager.setLoginTimeout(5);
        return DriverManager.getConnection(url, user, password);
    }

    /** 用于日志/报错的简短描述，故意不包含密码。 */
    public String describe() {
        return user + "@" + url;
    }

    private static Properties readConfigFile() {
        Properties properties = new Properties();
        Path path = Path.of(CONFIG_FILE);
        if (!Files.isRegularFile(path)) {
            return properties;
        }

        try (InputStream in = Files.newInputStream(path);
             InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            properties.load(reader);
            return properties;
        } catch (IOException e) {
            throw new IllegalStateException("读取 " + CONFIG_FILE + " 失败：" + e.getMessage(), e);
        }
    }

    /** 返回第一个不是 null 且不是空白字符串的值；都没有时返回最后一个（默认值）。 */
    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return values[values.length - 1];
    }

    /** 返回第一个不是 null 的值；用于允许空字符串的密码。 */
    private static String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return values[values.length - 1];
    }
}
