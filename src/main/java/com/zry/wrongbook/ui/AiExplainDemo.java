package com.zry.wrongbook.ui;

import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.service.AiService;
import com.zry.wrongbook.service.AiServiceException;
import com.zry.wrongbook.service.FallbackAiService;
import com.zry.wrongbook.service.HttpAiService;
import com.zry.wrongbook.service.MockAiService;

/**
 * 演示 AiService 的两种实现，以及“真实实现失败怎么办”：
 *
 * <ol>
 *   <li>MockAiService：离线、固定格式，两次调用结果一模一样，课堂演示就用它；</li>
 *   <li>HttpAiService：真正联网，只有配置了 apiKey 才会执行；</li>
 *   <li>手写 try-catch：失败后打印原因并回退到 Mock（第 3 段）；</li>
 *   <li>FallbackAiService：把上面的 try-catch 收进一个类，菜单里直接用（第 4 段）。</li>
 * </ol>
 *
 * <p>运行方式（在项目根目录）：</p>
 * <pre>
 * javac -encoding UTF-8 -d target/classes -cp "target/classes;GSON_JAR" src/main/java/com/zry/wrongbook/ui/AiExplainDemo.java
 * java "-Dstdout.encoding=UTF-8" -cp "target/classes;GSON_JAR" com.zry.wrongbook.ui.AiExplainDemo
 * </pre>
 */
public class AiExplainDemo {

    public static void main(String[] args) {
        Question question = new Question(1001L, "数学", "解方程 2x + 3 = 7", "x = 2");
        question.setWrongCount(4);

        // ================= 1. Mock：离线、稳定 =================
        System.out.println("===== 1. MockAiService（不联网，固定输出）=====");

        /*
         * 变量类型写成接口 AiService，右边换成 HttpAiService 也不用改这一行之后的代码。
         * 这就是“面向接口编程”：ui 只认识 explain，不关心背后是谁。
         */
        AiService aiService = new MockAiService();

        String first = aiService.explain(question);
        String second = aiService.explain(question);
        System.out.println(first);
        System.out.println("\n两次调用结果完全相同 = " + first.equals(second));

        // ================= 2. 同一个接口，换实现 =================
        System.out.println("\n===== 2. 同一接口换实现（含 0 次错误时的分支）=====");
        Question fresh = new Question(1002L, "英语", "apple 的中文意思是？", "苹果");
        fresh.setWrongCount(0);
        System.out.println(new MockAiService().explain(fresh));

        /*
         * 接口只有一个抽象方法，所以还能用 lambda 临时实现一个“极简讲解”，
         * 适合写测试或临时占位，不需要新建类。
         */
        AiService brief = q -> "【简版】" + q.getContent() + " → " + q.getAnswer();
        System.out.println("\nlambda 实现：" + brief.explain(question));

        // ================= 3. Http：没 key 就跳过，失败就回退 =================
        System.out.println("\n===== 3. HttpAiService =====");
        if (!HttpAiService.isConfigured()) {
            System.out.println("未配置 " + HttpAiService.ENV_API_KEY + "，跳过真实网络调用。");
            System.out.println("课堂演示用上面的 Mock 输出即可；要联调时设置系统环境变量后重开终端：");
            System.out.println("  [Environment]::SetEnvironmentVariable('" + HttpAiService.ENV_API_KEY
                    + "', '你的key', 'Machine')");
        } else {
            AiService httpService = HttpAiService.fromEnvironment();
            // 打出 key 的来源和长度（不含明文），方便确认读到的确实是系统环境变量
            System.out.println("配置：" + HttpAiService.describeConfiguration());
            try {
                System.out.println(httpService.explain(question));
            } catch (AiServiceException e) {
                /*
                 * 手写降级：catch 住已知的失败类型，打印原因，再换 Mock。
                 * 缺点是这个 try-catch 每个调用点都要抄一遍——第 4 段就是把它收起来。
                 */
                System.out.println("调用失败：" + e.getMessage());
                System.out.println("回退到 Mock 输出：\n" + new MockAiService().explain(question));
            }
        }

        // ================= 4. FallbackAiService：失败自动降级 =================
        System.out.println("\n===== 4. FallbackAiService（真实失败 → 自动 Mock）=====");

        /*
         * 故意做一个“必定失败”的实现，不联网、不配 key 也能演示降级流程：
         * 真实场景里这个位置是 HttpAiService，抛的是超时 / 401 / 断网。
         */
        AiService alwaysFails = q -> {
            throw new AiServiceException(
                    "模拟：AI 接口超时（60 秒）：https://open.bigmodel.cn/api/paas/v4/chat/completions");
        };

        /*
         * 降级组件把两份实现包在一起：explain 先调 alwaysFails，
         * 抛异常就把原因交给 notifier 打印，再改调 Mock 返回一段可打印的讲解。
         * 调用方拿到的仍然是 AiService，用法没有任何变化。
         */
        FallbackAiService degraded = new FallbackAiService(
                alwaysFails,
                new MockAiService(),
                message -> System.out.println("[降级] " + message));

        System.out.println(degraded.explain(question));
        System.out.println("\n本次共降级 " + degraded.fallbackCount() + " 次，程序照常往下走。");
    }
}
