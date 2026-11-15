package com.zry.wrongbook.ui;

import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.repository.QuestionBook;

import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;

/**
 * 第二步演示：边遍历边删除（错误写法 vs Iterator 正确写法）+ 导入去重。
 *
 * <p>运行方式（在 wrongbook 目录下）：</p>
 * <pre>
 * javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java).FullName
 * java -cp bin com.zry.wrongbook.ui.StepTwoDemo
 * </pre>
 *
 * <p>跑完能依次看到：</p>
 * <ol>
 *   <li>增强 for 里 remove 抛出的 ConcurrentModificationException 堆栈；</li>
 *   <li>改用 Iterator.remove 后正常删除、剩余数量正确；</li>
 *   <li>6 条导入数据（编号 103 重复）用 Set 去重前后数量对比。</li>
 * </ol>
 */
public class StepTwoDemo {

    public static void main(String[] args) {
        demoWrongWay();
        System.out.println();
        demoIteratorWay();
        System.out.println();
        demoImportDedup();
    }

    /** 第 1 步：故意用增强 for + questions.remove(q)，记录 CME。 */
    @SuppressWarnings("deprecation") // 演示用的错误方法被标了 @Deprecated
    private static void demoWrongWay() {
        System.out.println("========== 第 1 步：增强 for 里 remove（错误写法） ==========");
        QuestionBook book = sixQuestionBook();
        System.out.println("删除前共 " + book.size() + " 条：");
        printAll(book);

        try {
            book.removeByTagWrongWay("数学");
            // 只有被删元素恰好是最后一条时才会走到这里
            System.out.println("这次没抛异常：被删的“数学”正好在末尾，循环直接结束了。");
        } catch (ConcurrentModificationException e) {
            System.out.println(">>> 捕获到 ConcurrentModificationException，堆栈如下：");
            e.printStackTrace(System.out);
        }

        System.out.println("异常发生后集合里还剩 " + book.size()
                + " 条（只删掉了第一条，数据已经不一致）：");
        printAll(book);
    }

    /** 第 2 步：改用 Iterator.remove，重新运行确认正常。 */
    private static void demoIteratorWay() {
        System.out.println("========== 第 2 步：Iterator.remove（正确写法） ==========");
        QuestionBook book = sixQuestionBook();
        System.out.println("删除前共 " + book.size() + " 条：");
        printAll(book);

        int removed = book.removeByTag("数学");
        System.out.println("removeByTag(\"数学\") 删除 " + removed
                + " 条，剩余 " + book.size() + " 条：");
        printAll(book);
    }

    /** 第 3~5 步：6 条导入数据，其中 2 条编号重复，用 Set.add 去重并打印数量对比。 */
    private static void demoImportDedup() {
        System.out.println("========== 第 3~5 步：导入去重 ==========");

        List<Question> incoming = new ArrayList<>();
        incoming.add(new Question(101L, "数学", "2 + 2 = ?", "4"));
        incoming.add(new Question(102L, "英语", "cat 的中文意思？", "猫"));
        incoming.add(new Question(103L, "Java", "String 是可变的吗？", "不可变"));
        incoming.add(new Question(103L, "Java", "StringBuilder 可变吗？", "可变")); // 编号重复
        incoming.add(new Question(104L, "数学", "5 的阶乘是多少？", "120"));
        incoming.add(new Question(105L, "英语", "dog 的中文意思？", "狗"));

        System.out.println("准备导入 " + incoming.size() + " 条数据：");
        for (Question question : incoming) {
            System.out.println("  " + question);
        }

        QuestionBook book = new QuestionBook();
        int imported = book.importQuestions(incoming);
        int skipped = incoming.size() - imported;

        System.out.println("去重前：" + incoming.size() + " 条");
        System.out.println("去重后：" + imported + " 条（跳过 " + skipped + " 条重复编号）");
        System.out.println("现在错题本里共 " + book.size() + " 条：");
        printAll(book);
    }

    /** 造 6 条数据：数学 3 条，且“数学”不在最后，保证 remove 之后还有元素可遍历。 */
    private static QuestionBook sixQuestionBook() {
        QuestionBook book = new QuestionBook();
        book.add("数学", "3 的平方是多少？", "9");
        book.add("英语", "apple 的中文意思？", "苹果");
        book.add("数学", "三角形内角和是多少度？", "180");
        book.add("Java", "int 类型占几个字节？", "4");
        book.add("英语", "book 的复数形式？", "books");
        book.add("数学", "1 + 1 = ?", "2");
        return book;
    }

    /** 打印错题本里的全部内容。 */
    private static void printAll(QuestionBook book) {
        for (Question question : book.findAll()) {
            System.out.println("  " + question);
        }
    }
}
