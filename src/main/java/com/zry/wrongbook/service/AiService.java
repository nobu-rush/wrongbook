package com.zry.wrongbook.service;

import com.zry.wrongbook.entity.Question;

/**
 * 错题讲解服务（AI 讲解能力的接口）。
 *
 * <p>接口只定义一件事：给一道错题，返回一段可以直接打印的讲解。
 * 具体怎么得到这段文字由实现类决定：</p>
 * <ul>
 *   <li>{@link MockAiService}：本地拼固定模板，不联网、不要 key，课堂演示用；</li>
 *   <li>{@link HttpAiService}：真正调用大模型接口，需要配置 apiKey，用于联调。</li>
 * </ul>
 *
 * <p>service 层只依赖这个接口，不关心背后是 Mock 还是 HTTP，
 * 以后换成别家模型或本地模型，只加一个实现即可，调用方不用改。</p>
 */
@FunctionalInterface
public interface AiService {

    /**
     * 为一道错题生成讲解。
     *
     * @param q 错题，不能为 null
     * @return 可直接打印的中文讲解；不同实现格式可以不同，但同一实现应尽量稳定
     * @throws AiServiceException 远端调用失败、超时、返回格式不对等；Mock 实现不会抛
     */
    String explain(Question q);
}
