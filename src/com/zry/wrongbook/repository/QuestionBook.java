package com.zry.wrongbook.repository;

import com.zry.wrongbook.entity.Question;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 错题本仓库 QuestionBook（repository 层）。
 *
 * <p>用 ArrayList&lt;Question&gt; 保存全部错题，相当于一个内存中的小数据库。
 * 这一层负责“存”和“取”；下面的 main() 只用于自测，正式打印在 ui 层。</p>
 */
public class QuestionBook {

    /** 保存全部错题；final 表示这个集合对象本身不再被换掉 */
    private final List<Question> questions = new ArrayList<>();

    /** 下一个可用的编号，从 1 开始（题目的编号由仓库统一分配） */
    private long nextId = 1;

    /**
     * 新增一道错题：先校验，再用 nextId++ 生成编号并加入集合。
     *
     * <p>注意 nextId++ 是“先用后加”：这一次用 nextId 当前的值，
     * 自增发生在本次取值之后，所以第一题的编号是 1，第二题是 2。</p>
     *
     * @return 刚创建好的错题（已经带上编号）
     * @throws IllegalArgumentException 当标签、题目或答案为空时
     */
    public Question add(String tag, String content, String answer) {
        if (isBlank(tag) || isBlank(content) || isBlank(answer)) {
            throw new IllegalArgumentException("标签、题目、答案都不能为空");
        }

        Question question = new Question(nextId++, tag.trim(), content.trim(), answer.trim());
        questions.add(question);
        return question;
    }

    /** 判断字符串是否为 null 或只有空格。 */
    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    /**
     * 返回全部错题。
     * 这里返回一个新列表（副本），避免外部拿到后对列表增删。
     * 注意这是浅拷贝：列表里的 Question 对象还是同一批，改对象内部状态仍会影响仓库。
     */
    public List<Question> findAll() {
        return new ArrayList<>(questions);
    }

    /** 当前保存了多少道错题。 */
    public int size() {
        return questions.size();
    }

    /**
     * 按编号查找错题。
     *
     * <p>做法：遍历集合，按下标 get(i) 取出元素，比较它的 id。
     * 找不到时返回 null —— 所以调用方必须先用 if (q != null) 判空，
     * 否则会抛 NullPointerException。</p>
     *
     * @return 找到的错题；找不到返回 null
     */
    public Question findById(long id) {
        for (int i = 0; i < questions.size(); i++) {
            Question question = questions.get(i);
            if (question.getId() == id) {
                return question;
            }
        }
        return null;
    }

    /**
     * 删除指定标签的全部错题（正确写法：用 Iterator 自己的 remove）。
     *
     * <p>为什么不能直接 list.remove：增强 for 底层也是 Iterator，但编译器把 iterator
     * 藏起来了，我们只能调用 questions.remove(...)。这样集合的 modCount 变了，
     * 迭代器里的 expectedModCount 却没变，下一次 next() 就会抛
     * ConcurrentModificationException（简称 CME）。用 iterator.remove() 时，
     * 迭代器会同时更新这两个值，所以能安全地边遍历边删。</p>
     *
     * @return 实际删除的条数
     */
    public int removeByTag(String tag) {
        if (tag == null) {
            return 0;
        }

        int removed = 0;
        Iterator<Question> iterator = questions.iterator();
        while (iterator.hasNext()) {        // hasNext() 和 next() 必须成对使用
            Question question = iterator.next();
            if (tag.equals(question.getTag())) {
                iterator.remove();          // 关键：删的是迭代器，不是集合
                removed++;
            }
        }
        return removed;
    }

    /**
     * 【仅用于课堂演示，正式代码不要调用】增强 for 里直接 remove 的错误写法。
     *
     * <p>运行时会抛 ConcurrentModificationException。要注意：只有“被删元素后面
     * 还有元素”时才会抛。如果被删的恰好是最后一条，循环紧接着就结束了，不会走到
     * 下一次 next()，异常也就不会出现 —— 这正是这种写法最坑的地方：有时报错、
     * 有时不报，全看数据顺序。</p>
     */
    @Deprecated
    public int removeByTagWrongWay(String tag) {
        if (tag == null) {
            return 0;
        }

        int removed = 0;
        for (Question question : questions) {   // 增强 for 隐藏了 iterator
            if (tag.equals(question.getTag())) {
                questions.remove(question);     // 错误行：改集合，不改迭代器
                removed++;
            }
        }
        return removed;
    }

    /**
     * 批量导入错题，按编号去重，只保留第一次出现的编号。
     *
     * <p>用 Set&lt;Long&gt;.add 的返回值判断：返回 true 说明这个编号第一次出现，
     * 可以保留；返回 false 说明已经存在，这一条直接丢弃。不用先 contains 再 add，
     * 一次调用就能判断并登记。</p>
     *
     * @return 实际导入的条数（重复的已经跳过）
     */
    public int importQuestions(List<Question> incoming) {
        if (incoming == null) {
            return 0;
        }

        // 已经在本子里的编号也算“已存在”，避免导入后出现两条同号错题
        Set<Long> seenIds = new HashSet<>();
        for (Question existing : questions) {
            seenIds.add(existing.getId());
        }

        int imported = 0;
        for (Question question : incoming) {
            if (question == null) {
                continue;
            }
            if (!seenIds.add(question.getId())) {
                continue;                       // add 返回 false：编号重复，跳过
            }
            questions.add(question);
            imported++;
            // 导入的数据可能带很大的编号，把 nextId 顶上去，以后 add() 才不会撞号
            if (question.getId() >= nextId) {
                nextId = question.getId() + 1;
            }
        }
        return imported;
    }

    /**
     * 按标签统计错题数量，结果按标签字典序排列。
     *
     * <p>思路：先用 HashMap 累加（merge 一行搞定“没有就放 1，有就加 1”），
     * 再倒进 TreeMap。TreeMap 的 key 本身就是有序的，打印时不用再手动排序。</p>
     *
     * <p>注意：“字典序”用的是 String.compareTo，即 Unicode 码点顺序，
     * 所以 Java &lt; 数学 &lt; 英语。想按拼音排要另外传 Collator 比较器。</p>
     *
     * @return 按标签字典序排列的 TreeMap：key 是标签，value 是条数
     */
    public TreeMap<String, Integer> countByTag() {
        Map<String, Integer> counts = new HashMap<>();
        for (Question question : questions) {
            // add() 已经拦了 null，这里再防一手：TreeMap 不接受 null key
            if (question.getTag() == null) {
                continue;
            }
            // 等价于：有该 tag 就把值 +1，没有就先放 1
            counts.merge(question.getTag(), 1, Integer::sum);
        }
        return new TreeMap<>(counts);
    }

    /**
     * 临时 main 方法：演示录入 3 道题后打印，顺便验证 nextId 和判空。
     * 只用于自测，验证完可以删掉（正式代码在 ui 包下的 Main 里）。
     */
    public static void main(String[] args) {
        QuestionBook book = new QuestionBook();

        // 录入 3 道题，返回的编号应该依次是 1、2、3
        book.add("数学", "1 + 1 = ?", "2");
        book.add("英语", "apple 的中文", "苹果");
        book.add("Java", "int 占几个字节", "4");

        System.out.println("共 " + book.size() + " 道题：");
        for (Question q : book.findAll()) {
            System.out.println("  " + q);
        }

        // 找得到的情况：先判空再使用
        Question found = book.findById(2L);
        if (found != null) {
            System.out.println("编号 2 找到了：" + found);
        }

        // 找不到的情况：findById 返回 null
        Question missing = book.findById(99L);
        if (missing == null) {
            System.out.println("编号 99 没找到（findById 返回 null，必须判空）");
        }
    }
}