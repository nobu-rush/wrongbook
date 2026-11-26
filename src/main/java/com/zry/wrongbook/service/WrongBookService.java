package com.zry.wrongbook.service;

import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.repository.WrongBookRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 错题服务（service 层）。
 *
 * <p>职责：写“业务规则”，比如录入前要校验、提供按科目统计的入口。
 * 它自己不存数据，存数据交给 repository；它也不打印菜单，那属于 ui。</p>
 *
 * <p>repository 通过构造方法传进来，这样同一个 service 既能配内存仓库，
 * 也能配 JDBC 仓库，不需要改业务代码。</p>
 */
public class WrongBookService {

    private static final int MAX_SUBJECT_LENGTH = 50;
    private static final int MAX_QUESTION_LENGTH = 500;
    private static final int MAX_ANSWER_LENGTH = 500;

    /** service 依赖 repository 接口，而不是某个具体实现 */
    private final WrongBookRepository repository;

    /** 由调用方决定用哪个仓库（内存版 / 数据库版）。 */
    public WrongBookService(WrongBookRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("repository 不能为空");
        }
        this.repository = repository;
    }

    /**
     * 录入一条错题：校验 → 交给仓库保存（编号由仓库生成）。
     *
     * @return 保存成功的错题（带 id）
     * @throws IllegalArgumentException 当科目、题目或答案为空时
     */
    public WrongBookItem add(String subject, String question, String answer) {
        // 1. 业务校验：三个字段都不能是空白
        if (isBlank(subject) || isBlank(question) || isBlank(answer)) {
            throw new IllegalArgumentException("科目、题目、答案都不能为空");
        }

        // 2. 业务校验：长度不能超过数据库字段
        String trimmedSubject = subject.trim();
        String trimmedQuestion = question.trim();
        String trimmedAnswer = answer.trim();

        validateLength(trimmedSubject, MAX_SUBJECT_LENGTH, "科目");
        validateLength(trimmedQuestion, MAX_QUESTION_LENGTH, "题目");
        validateLength(trimmedAnswer, MAX_ANSWER_LENGTH, "答案");

        // 3. 组装实体；id 先留 0，保存时由仓库分配
        WrongBookItem item = new WrongBookItem(
                0,
                trimmedSubject,
                trimmedQuestion,
                trimmedAnswer);

        // 4. 真正的持久化交给 repository
        return repository.save(item);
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
     * 内存版遍历累加，数据库版用 GROUP BY，具体实现由仓库决定。
     *
     * @return Map&lt;科目, 数量&gt;，按科目首次出现的顺序排列
     */
    public Map<String, Integer> countBySubject() {
        return repository.countBySubject();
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

    /** 按 Unicode 码点校验长度，避免中文字符被错误地按字节计算。 */
    private void validateLength(String value, int maxLength, String fieldName) {
        int length = value.codePointCount(0, value.length());
        if (length > maxLength) {
            throw new IllegalArgumentException(
                    fieldName + "不能超过 " + maxLength + " 个字符");
        }
    }
}
