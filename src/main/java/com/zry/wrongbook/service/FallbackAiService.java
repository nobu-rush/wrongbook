package com.zry.wrongbook.service;

import com.zry.wrongbook.entity.Question;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * 带降级的 AiService：先走真实实现，失败就换成 Mock，并把原因报给调用方。
 *
 * <p>这个类是“装饰器（Decorator）”：它自己也实现 {@link AiService}，
 * 所以 ui 层拿到的仍然是一个普通的 AiService，不需要知道背后有几个实现、
 * 也不需要自己写 try-catch。</p>
 *
 * <p>为什么需要它：真实接口会超时、欠费、断网、返回 401，甚至返回空字符串。
 * 这些都不该让菜单崩掉或卡死。降级策略是：</p>
 * <ol>
 *   <li>调用时抛异常或返回空内容：本次改用 Mock，通过 notifier 打印原因，
 *       下次仍然先试真实实现——网络恢复后自动回到真实讲解；</li>
 *   <li>本类只负责“运行中失败”这一种情况；“没配 key / 有 key”由
 *       {@link AiServiceFactory} 在启动时决定，两种状态合起来就是
 *       {@link AiServiceFactory.State} 里的三种运行状态。</li>
 * </ol>
 *
 * <p>打印交给 notifier（{@code Consumer<String>}），而不是在 service 里直接
 * {@code System.out}：service 层不碰控制台，ui 传 {@code System.out::println} 即可；
 * 写测试时传一个收集列表，就能断言“有没有降级、原因对不对”。</p>
 */
public class FallbackAiService implements AiService {

    /** 真实实现；为 null 表示本次运行没启用（没配 key 或初始化失败），直接走 fallback */
    private final AiService primary;

    /** 兜底实现，通常是 {@link MockAiService}；它不联网，正常不会失败 */
    private final AiService fallback;

    /** 降级原因往哪里说（ui 传 System.out::println，测试传 list::add） */
    private final Consumer<String> notifier;

    /** 本次运行降级了几次，方便界面或测试确认“到底走没走到兜底” */
    private int fallbackCount;

    /** 最近一次调用是不是走了兜底；网络恢复后下一次成功会自动变回 false */
    private boolean lastCallFellBack;

    /**
     * @param primary 真实实现；null 表示“没有真实实现，只能兜底”
     * @param fallback 兜底实现，不能为 null
     * @param notifier 降级原因的接收者，不能为 null
     */
    public FallbackAiService(AiService primary, AiService fallback, Consumer<String> notifier) {
        this.primary = primary;
        this.fallback = Objects.requireNonNull(fallback, "fallback 不能为空");
        this.notifier = Objects.requireNonNull(notifier, "notifier 不能为空");
    }

    /** 默认把降级原因打印到控制台，方便演示。 */
    public FallbackAiService(AiService primary, AiService fallback) {
        this(primary, fallback, System.out::println);
    }

    @Override
    public String explain(Question q) {
        Objects.requireNonNull(q, "q 不能为空");

        // 一开始就没启用真实实现：不用每次都提示，启动时已经说过一次了
        if (primary == null) {
            return fallback.explain(q);
        }

        try {
            String text = primary.explain(q);
            // 空内容也算失败：真实接口偶尔会返回空字符串或只有空白的 content
            if (text == null || text.isBlank()) {
                throw new AiServiceException("真实 AI 返回了空讲解");
            }
            lastCallFellBack = false;
            return text;
        } catch (AiServiceException e) {
            // 接口约定内的失败：超时、401、断网、响应格式不对……
            fallbackCount++;
            lastCallFellBack = true;
            notifier.accept("真实 AI 调用失败：" + e.getMessage());
        } catch (RuntimeException e) {
            // 接口约定外的意外（空指针、反序列化 bug 等）也要兜住，菜单优先
            fallbackCount++;
            lastCallFellBack = true;
            notifier.accept("真实 AI 调用出现意外异常："
                    + e.getClass().getSimpleName() + "：" + e.getMessage());
        }

        notifier.accept("已降级为本地 Mock 讲解（离线模板，内容仅作演示），菜单不受影响。");
        return fallback.explain(q);
    }

    /** 本次运行已经降级了几次（0 表示一直用的真实实现，或压根没启用真实实现）。 */
    public int fallbackCount() {
        return fallbackCount;
    }

    /**
     * 最近一次调用是否降级了：对应“断网”状态，{@link AiServiceFactory#stateOf} 靠它判断。
     *
     * <p>用“最近一次”而不是“是否曾经”：网络恢复后再调一次成功后，
     * 菜单标题应当自己变回“有 Key”，而不是永远停在“断网降级”。</p>
     */
    public boolean degraded() {
        return lastCallFellBack;
    }

    /** 有没有真实实现；没有的话（primary 为 null）状态是“无 Key”，不是“有 Key”。 */
    public boolean hasPrimary() {
        return primary != null;
    }
}
