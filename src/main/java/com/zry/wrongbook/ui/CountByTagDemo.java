package com.zry.wrongbook.ui;

import com.zry.wrongbook.repository.QuestionBook;

import java.util.Map;
import java.util.TreeMap;

/**
 * 按标签统计错题数量（HashMap + merge → TreeMap 排序）的调用示例。
 *
 * <p>运行方式（在 wrongbook 目录下）：</p>
 * <pre>
 * javac -encoding UTF-8 -d bin (Get-ChildItem -Recurse -Filter *.java).FullName
 * java -cp bin com.zry.wrongbook.ui.CountByTagDemo
 * </pre>
 */
public class CountByTagDemo {

    public static void main(String[] args) {
        // 1. 准备数据：数学 3 条、英语 2 条、Java 1 条，共 6 条
        QuestionBook book = new QuestionBook();
        book.add("数学", "3 的平方是多少？", "9");
        book.add("英语", "apple 的中文意思？", "苹果");
        book.add("数学", "三角形内角和是多少度？", "180");
        book.add("Java", "int 类型占几个字节？", "4");
        book.add("英语", "book 的复数形式？", "books");
        book.add("数学", "1 + 1 = ?", "2");

        // 2. 调用：返回的 TreeMap 已经按标签字典序排好
        TreeMap<String, Integer> counts = book.countByTag();

        // 3. 打印：逐个 entry 输出，适合做成表格
        System.out.println("错题本共 " + book.size() + " 条，按标签统计：");
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            System.out.println("  " + entry.getKey() + "：" + entry.getValue() + " 条");
        }

        // 4. TreeMap 的 toString 也是按 key 顺序输出，调试时很方便
        System.out.println("直接打印 TreeMap：" + counts);

        // 5. 取某一个标签的数量：get 返回 Integer，可能为 null，注意判空
        Integer mathCount = counts.get("数学");
        if (mathCount != null) {
            System.out.println("“数学”共有 " + mathCount + " 条");
        }

        // 6. 顺手验证排序：firstKey / lastKey 是 TreeMap 特有的方法
        System.out.println("字典序第一个标签：" + counts.firstKey()
                + "，最后一个标签：" + counts.lastKey());

        // 需要按“插入顺序”或“数量从多到少”时，可以自己再排：
        // counts.entrySet().stream()
        //       .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
        //       .forEach(e -> System.out.println(e.getKey() + "=" + e.getValue()));
    }
}
