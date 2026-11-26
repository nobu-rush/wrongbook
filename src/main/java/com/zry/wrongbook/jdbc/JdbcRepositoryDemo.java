package com.zry.wrongbook.jdbc;

import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.repository.JdbcWrongBookRepository;

/**
 * JDBC 仓库自测：真实走一遍“新增 → 按编号查询 → 统计 → 删除”。
 *
 * <p>运行前先执行 sql/wrongbook.sql 建库建表。程序会插入一条
 * “联调测试”数据，验证完在 finally 里删掉，不会污染正式错题。</p>
 *
 * <p>运行方式（在项目根目录，PowerShell）：</p>
 * <pre>
 * $connector = "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j\8.4.0\mysql-connector-j-8.4.0.jar"
 * java "-Dstdout.encoding=UTF-8" -cp "target/classes;$connector" com.zry.wrongbook.jdbc.JdbcRepositoryDemo
 * </pre>
 */
public class JdbcRepositoryDemo {

    public static void main(String[] args) {
        DbConfig config = DbConfig.load();
        System.out.println("连接：" + config.describe());

        JdbcWrongBookRepository repository = new JdbcWrongBookRepository(config);
        int before = repository.count();
        System.out.println("测试前总数：" + before);

        WrongBookItem item = new WrongBookItem(
                0,
                "联调测试",
                "JDBC 仓库自测 " + System.currentTimeMillis(),
                "临时数据，验证后删除");

        try {
            repository.save(item);
            System.out.println("新增成功，数据库分配编号：" + item.getId());
            System.out.println("按编号查询：" + repository.findById(item.getId()).orElseThrow());
            System.out.println("测试后总数：" + repository.count());
            System.out.println("按科目统计：" + repository.countBySubject());
        } finally {
            // 只要插入成功拿到了编号，无论后面的查询是否成功，都把测试数据删掉
            if (item.getId() > 0) {
                boolean removed = repository.deleteById(item.getId());
                System.out.println("清理测试数据：" + (removed ? "已删除" : "未找到"));
            }
        }

        System.out.println("清理后总数：" + repository.count());
    }
}
