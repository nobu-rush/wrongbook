package com.zry.wrongbook.ui;

import com.sun.net.httpserver.HttpServer;
import com.zry.wrongbook.entity.Question;
import com.zry.wrongbook.service.AiService;
import com.zry.wrongbook.service.AiServiceFactory;
import com.zry.wrongbook.service.FallbackAiService;
import com.zry.wrongbook.service.HttpAiService;
import com.zry.wrongbook.service.MockAiService;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 演示 AiService 的三种运行状态：无 Key、有 Key、断网。
 *
 * <p>三种状态不是靠“拔网线”演示的，而是各造一个最小场景，课堂上一分钟能跑完：</p>
 * <ol>
 *   <li><b>无 Key</b>：直接用 {@link MockAiService}，也就是工厂在没配 key 时的返回值；</li>
 *   <li><b>有 Key</b>：本机起一个假的 {@code /chat/completions} 服务，返回一段
 *       合法 JSON。不用真 key、不联网，但 {@link HttpAiService} 走的
 *       拼 JSON → 发请求 → 解析响应 的代码一行不少，链路是真的；</li>
 *   <li><b>断网</b>：把假服务关掉，同一个 {@link HttpAiService} 再调一次。
 *       端口没人监听，抛 ConnectException，{@link FallbackAiService}
 *       打印原因并改用 Mock——等价于教室里网线被拔。</li>
 * </ol>
 *
 * <p>运行方式（在项目根目录，需要 Gson）：</p>
 * <pre>
 * java -cp "target/classes;GSON_JAR" com.zry.wrongbook.ui.AiStatesDemo
 * </pre>
 */
public class AiStatesDemo {

    public static void main(String[] args) throws Exception {
        Question question = new Question(2001L, "数学", "解方程 2x + 3 = 7", "x = 2");
        question.setWrongCount(2);

        // ============ 状态 1：无 Key ============
        System.out.println("===== 状态 1：无 Key =====");
        // 工厂在“没有 WRONGBOOK_AI_API_KEY”时返回的就是这个实现
        AiService noKey = new MockAiService();
        System.out.println("状态判断：" + AiServiceFactory.stateOf(noKey).label()
                + "（不联网，输出固定模板）");
        System.out.println(noKey.explain(question));

        // ============ 状态 2：有 Key ============
        System.out.println("\n===== 状态 2：有 Key =====");
        /*
         * 用本地假服务代替真实大模型：地址、key、model 都是假的，
         * 但 HttpAiService 内部的请求构造、超时、状态码判断、JSON 解析全是真代码。
         */
        HttpServer stub = startStubServer();
        int port = stub.getAddress().getPort();
        System.out.println("把 HttpAiService 指向本机的假接口：http://127.0.0.1:" + port
                + "/chat/completions");

        AiService http = new HttpAiService(
                "http://127.0.0.1:" + port, "demo-key", "demo-model", Duration.ofSeconds(5));

        /*
         * 和菜单里一样的组合：真实实现打头，Mock 兜底。
         * notifier 负责打印“为什么降级”，这里用 System.out 演示。
         */
        FallbackAiService online = new FallbackAiService(
                http, new MockAiService(), message -> System.out.println("[AI] " + message));

        System.out.println("状态判断：" + AiServiceFactory.stateOf(online).label());
        System.out.println(online.explain(question));

        // ============ 状态 3：断网 ============
        System.out.println("\n===== 状态 3：断网 =====");
        stub.stop(0);   // 关掉假接口：端口没人监听，等价于网络断了
        System.out.println("已关闭假接口，再调同一个 HttpAiService：");

        System.out.println("状态判断（调用前）：" + AiServiceFactory.stateOf(online).label());
        System.out.println(online.explain(question));
        System.out.println("状态判断（调用后）：" + AiServiceFactory.stateOf(online).label()
                + "，累计降级 " + online.fallbackCount() + " 次");
    }

    /**
     * 起一个只认 {@code /chat/completions} 的假接口，返回 OpenAI 兼容的最小 JSON。
     *
     * <p>端口传 0 让系统分配空闲端口，避免和本机其他服务撞车。</p>
     */
    private static HttpServer startStubServer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

        server.createContext("/chat/completions", exchange -> {
            // 内容用 \\n 转义，保证返回的是合法 JSON（真实换行会破坏字符串）
            String body = "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                    + "\"content\":\"考点：一元一次方程的移项与合并。\\n"
                    + "思路：2x = 7 - 3，x = 2。\\n"
                    + "易错点：移项要变号，最后代回原式检验。\"}}]}";

            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
            System.out.println("[假接口] 收到请求 " + exchange.getRequestMethod()
                    + " " + exchange.getRequestURI().getPath() + " → 返回演示 JSON");
        });

        server.start();
        return server;
    }
}
