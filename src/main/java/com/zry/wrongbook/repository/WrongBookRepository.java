package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.WrongBookItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 错题仓库接口（repository 层）。
 *
 * <p>接口只描述“仓库能做什么”，不关心数据到底放在哪里。
 * 目前有两个实现：</p>
 *
 * <ul>
 *   <li>{@link InMemoryWrongBookRepository}：数据放在 ArrayList 里，进程退出就没了；</li>
 *   <li>{@link JdbcWrongBookRepository}：数据放在 MySQL 的 wrong_book 表里。</li>
 * </ul>
 *
 * <p>service 层只依赖这个接口，所以从内存版换成数据库版时，
 * 业务代码一行都不用改。</p>
 */
public interface WrongBookRepository {

    /**
     * 保存一条新错题，并把仓库生成的编号回填到对象里。
     *
     * <p>编号由仓库负责：新增时把 id 设为 0，保存成功后用返回值的 id 为准。
     * 内存版对传入的正数 id 会保留（兼容导入），数据库版始终使用 AUTO_INCREMENT。</p>
     *
     * @return 带新编号的错题
     */
    WrongBookItem save(WrongBookItem item);

    /** 查询全部错题，按编号从小到大排列。 */
    List<WrongBookItem> findAll();

    /** 按编号查询；找不到时返回 Optional.empty()。 */
    Optional<WrongBookItem> findById(long id);

    /** 按编号删除，返回是否真的删掉了。 */
    boolean deleteById(long id);

    /** 当前一共有多少条错题。 */
    int count();

    /**
     * 按科目统计数量，按科目第一次出现的顺序排列。
     *
     * <p>内存版靠遍历累加，数据库版直接交给 SQL 的 GROUP BY。</p>
     */
    Map<String, Integer> countBySubject();
}
