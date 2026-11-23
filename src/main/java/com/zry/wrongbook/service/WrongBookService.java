package com.zry.wrongbook.service;

import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.repository.WrongBookRepository;
import com.zry.wrongbook.util.IdGenerator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 错题服务（service 层）。
 *
 * <p>职责：写“业务规则”，比如录入前要校验、要生成编号、要按科目统计。
 * 它自己不存数据，存数据交给 repository；它也不打印菜单，那属于 ui。</p>
 */
public class WrongBookService {

    /** service 依赖 repository，组合进来后用 private final 保证不会被换掉 */
    private final WrongBookRepository repository = new WrongBookRepository();

    /**
     * 录入一条错题：校验 → 生成编号 → 交给仓库保存。
     *
     * @return 保存成功的错题（带 id）
     * @throws IllegalArgumentException 当科目、题目或答案为空时
     */
    public WrongBookItem add(String subject, String question, String answer) {
        // 1. 业务校验：三个字段都不能是空白
        if (isBlank(subject) || isBlank(question) || isBlank(answer)) {
            throw new IllegalArgumentException("科目、题目、答案都不能为空");
        }

        // 2. 组装实体：编号来自 util 层
        WrongBookItem item = new WrongBookItem(
                IdGenerator.nextId(),
                subject.trim(),
                question.trim(),
                answer.trim());

        // 3. 真正的持久化交给 repository
        repository.save(item);
        return item;
    }

    /** 查询全部错题（直接转发给仓库）。 */
    public List<WrongBookItem> listAll() {
        return repository.findAll();
    }

    /** 按编号查询一条错题；找不到时 Optional 为空。 */
    public Optional<WrongBookItem> findById(long id) {
        return repository.findById(id);
    }

    /**
     * 按科目统计错题数量。
     * 这种“汇总计算”属于业务逻辑，所以放在 service 而不是 repository。
     *
     * @return Map&lt;科目, 数量&gt;，按科目首次出现的顺序排列
     */
    public Map<String, Integer> countBySubject() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (WrongBookItem item : repository.findAll()) {
            // 科目已存在就把数量 +1，不存在就放 1
            result.merge(item.getSubject(), 1, Integer::sum);
        }
        return result;
    }

    /** 删除一条错题，返回是否删除成功。 */
    public boolean remove(long id) {
        return repository.deleteById(id);
    }

    /** 错题总数。 */
    public int totalCount() {
        return repository.count();
    }

    /** 判断字符串是否为 null 或只有空格（Java 11+ 也可用 String.isBlank）。 */
    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}