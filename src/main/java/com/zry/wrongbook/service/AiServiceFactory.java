package com.zry.wrongbook.service;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 按环境变量决定“这一次到底用哪个 AiService 实现”。
 *
 * <p>只认一个开关：{@code WRONGBOOK_AI_API_KEY}（也可用
 * {@code -Dwrongbook.ai.apiKey}）。有 key 就走真实接口，没有就用离线 Mock，
 * 不需要在代码里写 if，也不用改菜单：</p>
 *
 * <pre>
 * 环境变量                返回的实现                              运行状态
 * ─────────────────────  ──────────────────────────────────────  ──────────
 * 没有 key               MockAiService                           无 Key
 * 有 key                 FallbackAiService(HttpAiService, Mock)  有 Key
 * 有 key 但调不通         FallbackAiService 内部换成 Mock          断网
 * </pre>
 *
 * <p>“断网”只能等真正发请求时才知道，所以它不在这里判断，而是由
 * {@link FallbackAiService} 在调用失败时降级；{@link #stateOf(AiService)}
 * 把这两处的信息合起来，统一回答“现在是三种状态里的哪一种”。</p>
 */
public final class AiServiceFactory {

    /** 三种运行状态，界面和演示都按它显示，避免各写各的说法。 */
    public enum State {

        /** 没配 key：从头到尾用 Mock，不联网 */
        NO_KEY("无 Key"),

        /** 配了 key 且这次没失败过：真实接口 */
        WITH_KEY("有 Key"),

        /** 配了 key，但某次调用失败后已经用了 Mock 兜底 */
        OFFLINE("断网降级");

        private final String label;

        State(String label) {
            this.label = label;
        }

        /** 给人看的名字，例如“无 Key”。 */
        public String label() {
            return label;
        }
    }

    private AiServiceFactory() {
        // 工具类，不需要实例
    }

    /**
     * 按当前环境变量组装 AiService。
     *
     * <p>返回的永远是“能直接用”的实现：无 key 时直接给 Mock；有 key 时给
     * {@link FallbackAiService}（里面已经包好 Mock），所以调用方看到的都是
     * {@link AiService}，不需要再判断状态。</p>
     *
     * @param notifier 状态和降级原因的接收者，ui 传 {@code System.out::println}
     */
    public static AiService fromEnvironment(Consumer<String> notifier) {
        Objects.requireNonNull(notifier, "notifier 不能为空");

        AiService mock = new MockAiService();

        // ---------- 状态 1：无 Key ----------
        if (!HttpAiService.isConfigured()) {
            notifier.accept("无 Key 模式：未配置 " + HttpAiService.ENV_API_KEY
                    + "，使用 MockAiService（离线模板），菜单 6 照常可用。");
            return mock;
        }

        // ---------- 状态 2：有 Key（失败时进入状态 3） ----------
        try {
            AiService http = HttpAiService.fromEnvironment();
            notifier.accept("有 Key 模式：使用 HttpAiService（" + HttpAiService.describeConfiguration()
                    + "），调用失败会自动降级到 Mock。");
            return new FallbackAiService(http, mock, notifier);
        } catch (RuntimeException e) {
            // key 有、但地址/模型写错：连实例都构造不出来，只能算“无 Key”状态
            notifier.accept("有 Key 但配置不合法：" + e.getMessage() + "；改用 MockAiService。");
            return mock;
        }
    }

    /**
     * 判断一个 AiService 现在处于哪种状态。
     *
     * <p>没包降级组件的就是“无 Key”；包了降级组件的看它有没有降级过：
     * 没降级过是“有 Key”，降级过就是“断网降级”。</p>
     */
    public static State stateOf(AiService service) {
        Objects.requireNonNull(service, "service 不能为空");
        if (service instanceof FallbackAiService fallback) {
            if (!fallback.hasPrimary()) {
                return State.NO_KEY;
            }
            return fallback.degraded() ? State.OFFLINE : State.WITH_KEY;
        }
        return State.NO_KEY;
    }
}
