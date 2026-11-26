package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.WrongBookItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 内存版错题仓库。
 *
 * <p>数据放在一个 ArrayList 里，相当于在内存中模拟一张表。
 * 适合课堂演示和没有 MySQL 的环境；进程一退出，数据就清空。</p>
 */
public class InMemoryWrongBookRepository implements WrongBookRepository {

    /** 内存中的错题列表，相当于数据库里的一行行记录 */
    private final List<WrongBookItem> items = new ArrayList<>();

    /** 下一条记录的编号；数据库版里这个工作由 AUTO_INCREMENT 完成 */
    private long nextId = 1;

    @Override
    public WrongBookItem save(WrongBookItem item) {
        if (item == null) {
            throw new IllegalArgumentException("错题不能为空");
        }

        // 正常情况下 service 传进来的 id 是 0，由仓库统一分配。
        // 保留“id 已存在”的兼容逻辑，方便以后做导入。
        long id = item.getId();
        if (id <= 0) {
            id = nextId++;
            item.setId(id);
        } else {
            nextId = Math.max(nextId, id + 1);
        }

        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId() == id) {
                items.set(i, item); // 覆盖旧记录
                return item;
            }
        }
        items.add(item); // 新记录
        return item;
    }

    @Override
    public List<WrongBookItem> findAll() {
        // 返回新列表，避免外面直接改动内部集合
        return new ArrayList<>(items);
    }

    @Override
    public Optional<WrongBookItem> findById(long id) {
        for (WrongBookItem item : items) {
            if (item.getId() == id) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean deleteById(long id) {
        return items.removeIf(item -> item.getId() == id);
    }

    @Override
    public int count() {
        return items.size();
    }

    @Override
    public Map<String, Integer> countBySubject() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (WrongBookItem item : items) {
            result.merge(item.getSubject(), 1, Integer::sum);
        }
        return result;
    }
}
