package com.zry.wrongbook.ui;

import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.repository.QuestionBook;

import java.util.List;

/**
 * 界面层 Main（ui 层）。
 *
 * <p>职责：调用 repository 完成“录入 5 道题 → 打印全部错题”，
 * 并演示 findById 找到 / 找不到两种情况的处理。</p>
 */
public class Main {

    public static void main(String[] args) {
        // 1. 创建错题本（相当于打开数据库）
        QuestionBook book = new QuestionBook();

        // 2. 录入 5 道错题（编号由 QuestionBook 用 nextId++ 自动分配）
        book.add("数学", "3 的平方是多少？", "9");
        book.add("数学", "三角形内角和是多少度？", "180");
        book.add("英语", "apple 的中文意思？", "苹果");
        book.add("英语", "book 的复数形式？", "books");
        book.add("Java", "int 类型占几个字节？", "4");

        // 3. 打印全部错题
        List<Question> all = book.findAll();
        System.out.println("错题本共 " + book.size() + " 道题：");
        for (Question q : all) {
            System.out.println("  " + q);
        }

        // 4. findById：找到的情况，先判空再使用
        Question found = book.findById(3L);
        if (found != null) {
            System.out.println("编号 3 找到：" + found);
        } else {
            System.out.println("编号 3 不存在");
        }

        // 5. findById：找不到的情况，返回 null，必须判空
        Question missing = book.findById(100L);
        if (missing != null) {
            System.out.println("编号 100 找到：" + missing);
        } else {
            System.out.println("编号 100 不存在");
        }
    }
}