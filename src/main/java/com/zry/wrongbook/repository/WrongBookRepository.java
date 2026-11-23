package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.WrongBookItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 错题仓库（repository 层）。
 *
 * <p>职责：只负责“存”和“取”，相当于一个小型数据库。
 * 这里为了不引入数据库，用内存中的 ArrayList 来模拟一张表。
 * 以后换成 MySQL / JDBC 时，只需要改这一层，其他层不用动。</p>
 */
public class WrongBookRepository {

    /** 内存中的错题列表，相当于数据库里的一行行记录 */
    private final List<WrongBookItem> items = new ArrayList<>();

    /**
     * 保存一条错题。
     * 如果 id 已经存在就覆盖（相当于更新），否则追加（相当于新增）。
     */
    public void save(WrongBookItem item) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId() == item.getId()) {
                items.set(i, item); // 覆盖旧记录
                return;
            }
        }
        items.add(item); // 新记录
    }

    /** 查询全部错题。返回新列表，避免外面直接改动内部集合。 */
    public List<WrongBookItem> findAll() {
        return new ArrayList<>(items);
    }

    /**
     * 按 id 查询一条错题。
     * 找不到时返回 Optional.empty()，调用方就不用担心 null 了。
     */
    public Optional<WrongBookItem> findById(long id) {
        for (WrongBookItem item : items) {
            if (item.getId() == id) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    /** 按 id 删除，返回是否真的删掉了。 */
    public boolean deleteById(long id) {
        return items.removeIf(item -> item.getId() == id);
    }

    /** 当前一共有多少条错题。 */
    public int count() {
        return items.size();
    }
}