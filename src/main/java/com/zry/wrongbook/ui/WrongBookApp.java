package com.zry.wrongbook.ui;

import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.service.WrongBookService;

import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * 控制台界面（ui 层）。
 *
 * <p>职责：只负责“和用户打交道”——打印菜单、读键盘输入、把结果打印出来。
 * 不写校验规则，也不碰集合，业务全部委托给 service。</p>
 */
public class WrongBookApp {

    /** 整个程序只有一个 service 实例 */
    private static final WrongBookService service = new WrongBookService();

    /** 读取控制台输入 */
    private static final Scanner scanner = new Scanner(System.in);

    /** 程序入口：VS Code 里点这个方法的 Run 即可运行 */
    public static void main(String[] args) {
        System.out.println("欢迎使用错题本（分层结构示例）");

        // 死循环：一直显示菜单，直到用户选 0 才 return 退出
        while (true) {
            printMenu();
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    addWrongBook();
                    break;
                case "2":
                    listAll();
                    break;
                case "3":
                    countBySubject();
                    break;
                case "4":
                    findById();
                    break;
                case "5":
                    deleteById();
                    break;
                case "0":
                    System.out.println("已退出，再见！");
                    return; // 结束 main 方法，程序退出
                default:
                    System.out.println("没有这个选项，请重新输入。");
            }
        }
    }

    /** 打印菜单 */
    private static void printMenu() {
        System.out.println();
        System.out.println("=== 错题本 ===");
        System.out.println("1. 录入错题");
        System.out.println("2. 查看全部错题");
        System.out.println("3. 按科目统计");
        System.out.println("4. 按编号查询");
        System.out.println("5. 删除错题");
        System.out.println("0. 退出");
        System.out.print("请选择：");
    }

    /** 录入错题：读三个字段，交给 service 处理 */
    private static void addWrongBook() {
        System.out.print("科目（如 数学）：");
        String subject = scanner.nextLine();

        System.out.print("题目：");
        String question = scanner.nextLine();

        System.out.print("正确答案：");
        String answer = scanner.nextLine();

        try {
            WrongBookItem item = service.add(subject, question, answer);
            System.out.println("录入成功：" + item);
        } catch (IllegalArgumentException e) {
            // service 校验失败时抛出的异常，在这里变成一句友好提示
            System.out.println("录入失败：" + e.getMessage());
        }
    }

    /** 查看全部错题 */
    private static void listAll() {
        List<WrongBookItem> items = service.listAll();
        if (items.isEmpty()) {
            System.out.println("错题本还是空的，先按 1 录入一条吧。");
            return;
        }
        System.out.println("共 " + items.size() + " 条错题：");
        for (WrongBookItem item : items) {
            System.out.println("  " + item);
        }
    }

    /** 按科目统计 */
    private static void countBySubject() {
        Map<String, Integer> counts = service.countBySubject();
        if (counts.isEmpty()) {
            System.out.println("还没有任何错题。");
            return;
        }
        System.out.println("按科目统计：");
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            System.out.println("  " + entry.getKey() + "：" + entry.getValue() + " 条");
        }
    }

    /** 按编号查询一条错题 */
    private static void findById() {
        Long id = readId();
        if (id == null) {
            return;
        }

        WrongBookItem found = service.findById(id).orElse(null);
        if (found == null) {
            System.out.println("编号 " + id + " 不存在。");
        } else {
            System.out.println("找到：" + found);
        }
    }

    /** 按编号删除一条错题 */
    private static void deleteById() {
        Long id = readId();
        if (id == null) {
            return;
        }

        if (service.remove(id)) {
            System.out.println("已删除编号 " + id + "。");
        } else {
            System.out.println("编号 " + id + " 不存在，未删除。");
        }
    }

    /** 读取一个编号；输入不是数字时返回 null */
    private static Long readId() {
        System.out.print("编号：");
        String text = scanner.nextLine().trim();
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            System.out.println("编号必须是数字。");
            return null;
        }
    }
}