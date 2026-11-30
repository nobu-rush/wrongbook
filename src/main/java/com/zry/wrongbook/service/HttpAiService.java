package com.zry.wrongbook.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zry.wrongbook.entity.Question;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/**
 * 真正联网的 AiService 实现：调用 OpenAI 兼容的 /chat/completions 接口。
 *
 * <p>默认对接智谱 GLM（{@code https://open.bigmodel.cn/api/paas/v4}，模型
 * {@code glm-4-flash}）。DeepSeek、通义千问、Kimi、OpenAI 等也支持这一套请求/响应格式，
 * 设置 {@code WRONGBOOK_AI_BASE_URL} 和 {@code WRONGBOOK_AI_MODEL} 就能换服务商，代码一行不用动。</p>
 *
 * <p>配置来源（前面的优先）：</p>
 * <ol>
 *   <li>环境变量：{@code WRONGBOOK_AI_API_KEY}、{@code WRONGBOOK_AI_BASE_URL}、
 *       {@code WRONGBOOK_AI_MODEL}；</li>
 *   <li>JVM 参数：{@code -Dwrongbook.ai.apiKey=...}、{@code -Dwrongbook.ai.baseUrl=...}、
 *       {@code -Dwrongbook.ai.model=...}。</li>
 * </ol>
 *
 * <p>key 只从本机配置读，不写进代码，也不要提交到 Git。
 * 课堂演示请用 {@link MockAiService}：不需要 key、不联网、输出稳定。</p>
 */
public class HttpAiService implements AiService {

    public static final String ENV_API_KEY = "WRONGBOOK_AI_API_KEY";
    public static final String ENV_BASE_URL = "WRONGBOOK_AI_BASE_URL";
    public static final String ENV_MODEL = "WRONGBOOK_AI_MODEL";

    /** 默认对接智谱 GLM（BigModel v4，OpenAI 兼容）；换别家用环境变量覆盖 */
    private static final String DEFAULT_BASE_URL = "https://open.bigmodel.cn/api/paas/v4";
    private static final String DEFAULT_MODEL = "glm-4-flash";

    /** OpenAI 兼容协议里聊天接口的固定路径 */
    private static final String CHAT_PATH = "/chat/completions";

    /** 系统提示词：限制输出格式和长度，避免把整段 Markdown 直接糊到控制台 */
    private static final String SYSTEM_PROMPT = """
            你是中学错题讲解助手。请用简体中文回答，只输出纯文本，
            不要使用 Markdown 标题、列表符号或代码块。
            讲解必须包含三段，每段以“考点：”“思路：”“易错点：”开头，
            总字数控制在 200 字以内。""";

    private final HttpClient httpClient;
    private final URI endpoint;
    private final String apiKey;
    private final String model;
    private final Duration timeout;

    /**
     * @param baseUrl 例如 {@code https://api.deepseek.com}；也可以直接给完整的
     *                {@code https://api.deepseek.com/chat/completions}
     * @param apiKey  接口密钥，不能为空白
     * @param model   模型名，例如 {@code deepseek-chat}
     * @param timeout 整个请求（含等待响应）的超时时间
     */
    public HttpAiService(String baseUrl, String apiKey, String model, Duration timeout) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("baseUrl 不能为空");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("apiKey 不能为空");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model 不能为空");
        }
        this.endpoint = toEndpoint(baseUrl);
        this.apiKey = apiKey.trim();
        this.model = model.trim();
        this.timeout = Objects.requireNonNull(timeout, "timeout 不能为空");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public HttpAiService(String baseUrl, String apiKey, String model) {
        this(baseUrl, apiKey, model, Duration.ofSeconds(60));
    }

    /** 按“环境变量 → JVM 参数 → 默认值”的读取顺序构造实例，缺少 key 时给出明确提示。 */
    public static HttpAiService fromEnvironment() {
        String apiKey = lookup(ENV_API_KEY, "wrongbook.ai.apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiServiceException(
                    "未配置 AI 接口密钥：请设置环境变量 " + ENV_API_KEY
                            + "（或加 JVM 参数 -Dwrongbook.ai.apiKey=...）；"
                            + "课堂演示不需要真实调用，直接用 MockAiService 即可");
        }

        String baseUrl = defaultIfBlank(lookup(ENV_BASE_URL, "wrongbook.ai.baseUrl"), DEFAULT_BASE_URL);
        String model = defaultIfBlank(lookup(ENV_MODEL, "wrongbook.ai.model"), DEFAULT_MODEL);
        return new HttpAiService(baseUrl, apiKey, model, Duration.ofSeconds(60));
    }

    /** 有没有配置 key；没有时调用方应跳过真实请求（课堂环境通常没有）。 */
    public static boolean isConfigured() {
        String apiKey = lookup(ENV_API_KEY, "wrongbook.ai.apiKey");
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * 演示和日志用的配置摘要：key 从哪来、长度多少、最终请求地址和模型。
     *
     * <p>故意不输出 key 明文：控制台、截图、日志都可能外传，
     * 只报来源和长度就够排查“是不是根本没读到系统变量”了。</p>
     */
    public static String describeConfiguration() {
        String apiKey = lookup(ENV_API_KEY, "wrongbook.ai.apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            return "未配置 key（环境变量 " + ENV_API_KEY + " 为空，也没有 -Dwrongbook.ai.apiKey）";
        }

        String envValue = System.getenv(ENV_API_KEY);
        String source = envValue != null && !envValue.isBlank()
                ? "环境变量 " + ENV_API_KEY
                : "JVM 参数 -Dwrongbook.ai.apiKey";

        String baseUrl = defaultIfBlank(lookup(ENV_BASE_URL, "wrongbook.ai.baseUrl"), DEFAULT_BASE_URL);
        String model = defaultIfBlank(lookup(ENV_MODEL, "wrongbook.ai.model"), DEFAULT_MODEL);
        return "key 来自 " + source + "（长度 " + apiKey.length() + "），地址 "
                + toEndpoint(baseUrl) + "，model=" + model;
    }

    @Override
    public String explain(Question q) {
        Objects.requireNonNull(q, "q 不能为空");

        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(buildRequestBody(q), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new AiServiceException(
                    "AI 接口超时（" + timeout.toSeconds() + " 秒）：" + describeEndpoint(), e);
        } catch (IOException e) {
            // 断网、DNS 解析失败、连接被拒都会走到这里
            throw new AiServiceException("调用 AI 接口失败：" + describeEndpoint()
                    + "（" + e.getClass().getSimpleName() + "）", e);
        } catch (InterruptedException e) {
            // 恢复中断标记，别把中断状态吃掉
            Thread.currentThread().interrupt();
            throw new AiServiceException("等待 AI 接口响应时被中断", e);
        }

        String body = response.body() == null ? "" : response.body();
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            String detail = "AI 接口返回 HTTP " + status + "：" + abbreviate(describeApiError(body));
            if (status == 401 || status == 403) {
                // 最常见的坑：key 和服务商对不上（比如拿智谱的 key 去请求 DeepSeek 的地址）
                detail += "。请确认 key 属于 " + describeEndpoint() + " 这一家服务商；"
                        + "默认地址是智谱 GLM（key 形如“32位id.16位secret”），"
                        + "换别家请设置环境变量 " + ENV_BASE_URL + " 和 " + ENV_MODEL;
            }
            throw new AiServiceException(detail);
        }

        return extractContent(body);
    }

    /**
     * 拼请求体。用 Gson 的 JsonObject 组装，而不是手写字符串拼接：
     * 题干里出现引号、换行、反斜杠时，手拼的 JSON 很容易坏掉。
     */
    private String buildRequestBody(Question q) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        // 温度调低，讲解更稳定、少发散
        body.addProperty("temperature", 0.2);
        body.addProperty("max_tokens", 800);

        JsonArray messages = new JsonArray();
        messages.add(message("system", SYSTEM_PROMPT));
        messages.add(message("user", buildUserPrompt(q)));
        body.add("messages", messages);

        return body.toString();
    }

    private static JsonObject message(String role, String content) {
        JsonObject message = new JsonObject();
        message.addProperty("role", role);
        message.addProperty("content", content);
        return message;
    }

    private static String buildUserPrompt(Question q) {
        return "科目：" + blankToDefault(q.getTag(), "未标注") + "\n"
                + "题目：" + blankToDefault(q.getContent(), "（题干为空）") + "\n"
                + "正确答案：" + blankToDefault(q.getAnswer(), "（答案为空）") + "\n"
                + "已错次数：" + q.getWrongCount() + "\n"
                + "请按约定格式讲解这道题。";
    }

    /**
     * 从响应 JSON 里取 choices[0].message.content。
     *
     * <p>用 JsonParser 树模型而不是再建 DTO：这里只关心一个嵌套字段，
     * 建一个包含 choices/message 两层结构的 DTO 反而更啰嗦。</p>
     */
    private static String extractContent(String body) {
        JsonObject root;
        try {
            root = JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new AiServiceException("AI 返回的不是合法 JSON 对象：" + abbreviate(body), e);
        }

        JsonElement choices = root.get("choices");
        if (choices == null || !choices.isJsonArray() || choices.getAsJsonArray().isEmpty()) {
            throw new AiServiceException("AI 返回里没有 choices 数组：" + abbreviate(body));
        }

        JsonElement first = choices.getAsJsonArray().get(0);
        if (!first.isJsonObject()) {
            throw new AiServiceException("choices[0] 不是对象：" + abbreviate(body));
        }

        JsonElement message = first.getAsJsonObject().get("message");
        if (message == null || !message.isJsonObject()) {
            throw new AiServiceException("choices[0].message 缺失：" + abbreviate(body));
        }

        JsonElement content = message.getAsJsonObject().get("content");
        if (content == null || !content.isJsonPrimitive()) {
            throw new AiServiceException("choices[0].message.content 缺失：" + abbreviate(body));
        }

        String text = content.getAsString().strip();
        if (text.isEmpty()) {
            throw new AiServiceException("AI 返回的讲解为空");
        }
        return text;
    }

    /** 尽量从 {"error":{"message":...}} 里取人能看懂的报错，取不到就用原始响应。 */
    private static String describeApiError(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonElement error = root.get("error");
            if (error != null && error.isJsonObject()) {
                JsonElement message = error.getAsJsonObject().get("message");
                if (message != null && message.isJsonPrimitive()) {
                    return message.getAsString();
                }
            }
        } catch (RuntimeException ignored) {
            // 不是 JSON（比如网关返回的 HTML），走下面的原文兜底
        }
        return body;
    }

    /** 报错里只出现地址，不出现 key。 */
    private String describeEndpoint() {
        return endpoint.getScheme() + "://" + endpoint.getRawAuthority() + endpoint.getPath();
    }

    private static URI toEndpoint(String baseUrl) {
        String url = baseUrl.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        if (!url.endsWith(CHAT_PATH)) {
            url = url + CHAT_PATH;
        }
        try {
            return URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("AI 接口地址不合法：" + url, e);
        }
    }

    private static String abbreviate(String text) {
        String oneLine = text.replace('\r', ' ').replace('\n', ' ').strip();
        return oneLine.length() <= 200 ? oneLine : oneLine.substring(0, 200) + "…";
    }

    private static String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    /** 环境变量优先，其次 JVM 参数；都没有返回 null。 */
    private static String lookup(String envName, String propertyName) {
        String value = System.getenv(envName);
        if (value == null || value.isBlank()) {
            value = System.getProperty(propertyName);
        }
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String defaultIfBlank(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }
}
