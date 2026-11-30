package com.zry.wrongbook.service;

import com.zry.wrongbook.entity.Question;

import java.util.Objects;

/**
 * 本地模拟实现：不联网、不要 key、没有随机数，同一道题每次输出完全一致。
 *
 * <p>用途是课堂演示和写单元测试：AI 接口偶尔超时、要花钱、内容还会变，
 * 直接拿它当“外部依赖”演示会让课堂节奏失控。MockAiService 把这段不确定性
 * 换成一个固定模板，既能把“调用 AI”这条流程走通，又保证每次输出一样。</p>
 *
 * <p>输出格式固定为 6 行，标题带【】，方便肉眼对照：</p>
 * <pre>
 * 【题目】……
 * 【科目】……（已错 n 次）
 * 【参考答案】……
 * 【考点】……
 * 【思路】……
 * 【易错点】……
 * </pre>
 */
public class MockAiService implements AiService {

    /** 讲解正文的固定框架，具体文字按题目字段拼进去 */
    @Override
    public String explain(Question q) {
        Objects.requireNonNull(q, "q 不能为空");

        String tag = blankToDefault(q.getTag(), "综合");
        String content = blankToDefault(q.getContent(), "（题干为空）");
        String answer = blankToDefault(q.getAnswer(), "（答案为空）");

        StringBuilder text = new StringBuilder();
        text.append("【题目】").append(content).append('\n');
        text.append("【科目】").append(tag)
                .append("（已错 ").append(q.getWrongCount()).append(" 次）").append('\n');
        text.append("【参考答案】").append(answer).append('\n');
        text.append("【考点】本题考查").append(tag).append("基础知识点：提取题目条件并套用对应规则。").append('\n');
        text.append("【思路】1. 读题划出已知条件和所求；")
                .append("2. 确定要用到的公式或定理；")
                .append("3. 按步骤计算；")
                .append("4. 把结果代回原题检验。").append('\n');

        /*
         * 分支也只用题目里已有的数据，不读时间、不用 Random，
         * 所以“同一道题 → 同一段文字”这个性质始终成立。
         */
        text.append("【易错点】");
        if (q.getWrongCount() >= 3) {
            text.append("已错 ").append(q.getWrongCount())
                    .append(" 次，建议把每一步写全再对照答案，重点检查符号和单位。");
        } else {
            text.append("注意题目里的限定词，别漏看条件，也别抄错数字。");
        }

        return text.toString();
    }

    private static String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }
}
