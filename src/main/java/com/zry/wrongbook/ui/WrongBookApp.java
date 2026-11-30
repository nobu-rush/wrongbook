package com.zry.wrongbook.ui;

import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.entity.WrongBookItem;
import com.zry.wrongbook.jdbc.DbConfig;
import com.zry.wrongbook.repository.InMemoryWrongBookRepository;
import com.zry.wrongbook.repository.JdbcWrongBookRepository;
import com.zry.wrongbook.repository.WrongBookDataException;
import com.zry.wrongbook.repository.WrongBookRepository;
import com.zry.wrongbook.service.AiService;
import com.zry.wrongbook.service.AiServiceException;
import com.zry.wrongbook.service.AiServiceFactory;
import com.zry.wrongbook.service.WrongBookService;
import com.zry.wrongbook.util.ConsoleEncoding;

import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * 控制台界面（ui 层）。
 *
 * <p>职责：只负责“和用户打交道”——打印菜单、读键盘输入、把结果打印出来。
 * 不写校验规则，也不碰数据库，业务全部委托给 service。</p>
 *
 * <p>默认使用 MySQL，数据会保存到 wrong_book 表里；如果只想临时演示、
 * 不想依赖数据库，启动时加 {@code --memory} 改用内存仓库。</p>
 */
public class WrongBookApp {

    /** 先按控制台实际代码页配置输出，避免 UTF-8/GBK 对不上导致中文乱码。 */
    static {
        ConsoleEncoding.configureStreams();
    }

    /** 业务服务；具体用内存仓库还是数据库仓库，由 main 决定后传进来 */
    private final WrongBookService service;

    /**
     * AI 讲解服务。
     *
     * <p>具体是哪个实现由 {@link AiServiceFactory} 按环境变量决定：没配 key 就是
     * Mock，配了 key 就是带降级的 Http。菜单只当普通 {@link AiService} 用，
     * 标题栏会显示当前处于三种状态里的哪一种。</p>
     */
    private final AiService aiService;

    /** 数据源名称，只用于界面提示 */
    private final String dataSourceName;

    /** 读取控制台输入 */
    private final Scanner scanner = createScanner();

    public WrongBookApp(WrongBookService service, String dataSourceName, AiService aiService) {
        this.service = service;
        this.dataSourceName = dataSourceName;
        this.aiService = aiService;
    }

    /** 程序入口：VS Code 里点这个方法的 Run 即可运行（默认 MySQL）。 */
    public static void main(String[] args) {
        boolean useMemory = false;
        for (String arg : args) {
            if ("--memory".equals(arg)) {
                useMemory = true;
            }
        }

        try {
            WrongBookRepository repository;
            String dataSourceName;

            if (useMemory) {
                repository = new InMemoryWrongBookRepository();
                dataSourceName = "内存";
            } else {
                // 默认数据库版：配置从环境变量 / config.properties / 默认值读取
                repository = new JdbcWrongBookRepository(DbConfig.load());
                dataSourceName = "MySQL";
            }

            WrongBookService service = new WrongBookService(repository);

            /*
             * AI 讲解：由环境变量决定用哪个实现——没 key 用 Mock，有 key 用 Http，
             * 调用失败再自动降级回 Mock。三种状态都由 AiServiceFactory 判断。
             */
            AiService aiService = AiServiceFactory.fromEnvironment(
                    message -> System.out.println("[AI] " + message));

            System.out.println("欢迎使用错题本（分层结构示例）");
            System.out.println("当前数据源：" + (useMemory
                    ? "内存（退出后清空）"
                    : "MySQL（wrongbook.wrong_book，重启后数据还在）"));
            System.out.println("现有错题：" + service.totalCount() + " 条");
            new WrongBookApp(service, dataSourceName, aiService).run();
        } catch (WrongBookDataException e) {
            System.out.println("数据库初始化失败：" + e.getMessage());
            System.out.println("请先执行 sql/wrongbook.sql 建库建表，再检查 config.properties 或环境变量。");
            System.out.println("如果只想临时试用，不保存数据，请在运行参数里加 --memory。");
        } catch (IllegalStateException e) {
            System.out.println("配置错误：" + e.getMessage());
            System.out.println("可以从 config.properties.example 复制一份 config.properties，填写 db.password。");
        }
    }

    /**
     * 创建控制台输入器。
     *
     * <p>输入编码必须和终端一致：GBK 终端按 GBK 读，UTF-8 终端按 UTF-8 读。
     * {@link ConsoleEncoding} 会根据 Java 探测到的控制台编码自动选择；
     * 如果判断不对，可以用 {@code -Dwrongbook.console.encoding=GBK} 或
     * {@code -Dwrongbook.console.encoding=UTF-8} 强制指定。</p>
     */
    private static Scanner createScanner() {
        return new Scanner(new InputStreamReader(System.in, ConsoleEncoding.charset()));
    }

    /** 一直显示菜单，直到用户选 0 或输入结束（例如管道输入读完）。 */
    private void run() {
        while (true) {
            printMenu();

            String choice;
            try {
                choice = scanner.nextLine().trim();
            } catch (NoSuchElementException e) {
                // 用管道喂输入时，读完会到这里，直接当成退出
                System.out.println();
                System.out.println("已退出，再见！");
                return;
            }

            try {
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
                    case "6":
                        explainById();
                        break;
                    case "0":
                        System.out.println("已退出，再见！");
                        return;
                    default:
                        System.out.println("没有这个选项，请重新输入。");
                }
            } catch (WrongBookDataException e) {
                // 数据库临时故障不应让整个程序崩掉，提示后继续显示菜单
                System.out.println("数据库操作失败：" + e.getMessage());
            } catch (RuntimeException e) {
                // 最后一道保险：任何没预料到的异常都只影响这一次操作，菜单继续
                System.out.println("操作失败：" + e.getMessage());
            }
        }
    }

    /** 打印菜单 */
    private void printMenu() {
        System.out.println();
        System.out.println("=== 错题本（" + dataSourceName + "） | AI："
                + AiServiceFactory.stateOf(aiService).label() + " ===");
        System.out.println("1. 录入错题");
        System.out.println("2. 查看全部错题");
        System.out.println("3. 按科目统计");
        System.out.println("4. 按编号查询");
        System.out.println("5. 删除错题");
        System.out.println("6. AI 讲解（真实调用失败自动降级）");
        System.out.println("0. 退出");
        System.out.print("请选择：");
    }

    /** 录入错题：读三个字段，交给 service 处理 */
    private void addWrongBook() {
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
    private void listAll() {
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
    private void countBySubject() {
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
    private void findById() {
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
    private void deleteById() {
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

    /**
     * 按编号取一条错题，交给 AI 讲解。
     *
     * <p>正常情况下 {@link FallbackAiService} 已经把超时、断网、401 这类问题
     * 降级成 Mock 了，这里的 try-catch 是留给“连兜底都失败”的极端情况：
     * 顶多丢掉这一条讲解，不能让菜单消失。</p>
     */
    private void explainById() {
        Long id = readId();
        if (id == null) {
            return;
        }

        WrongBookItem item = service.findById(id).orElse(null);
        if (item == null) {
            System.out.println("编号 " + id + " 不存在。");
            return;
        }

        System.out.println();
        System.out.println("===== AI 讲解 =====");
        System.out.println(item);

        try {
            System.out.println();
            System.out.println(aiService.explain(toQuestion(item)));
        } catch (AiServiceException e) {
            // 真实实现和 Mock 都没给出结果：只放弃这一条，回到菜单
            System.out.println("AI 讲解失败：" + e.getMessage());
            System.out.println("本条跳过，已回到菜单。");
        }
    }

    /**
     * 把 WrongBookItem 转成 AiService 需要的 Question。
     *
     * <p>两个实体字段名不同（subject/question/tag/content），但说的是同一道题。
     * 这种“适配”写在 ui 层最合适：service 和 entity 都不用为了对方改字段。</p>
     */
    private static Question toQuestion(WrongBookItem item) {
        Question question = new Question(
                item.getId(), item.getSubject(), item.getQuestion(), item.getAnswer());
        question.setWrongCount(item.getWrongCount());
        return question;
    }

    /** 读取一个编号；输入不是数字时返回 null */
    private Long readId() {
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
