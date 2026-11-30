package com.zry.wrongbook.entity;

import com.google.gson.annotations.SerializedName;

/**
 * 错题实体类 Question（五个 private 字段 + 构造方法 + getter/setter + addWrongOnce + toString）。
 *
 * <p>entity 层的类只负责“装数据”：不打印、不读键盘、不连数据库。
 * 这样以后换成界面程序或 Web 程序时，这个类可以原样复用。</p>
 *
 * <p>Gson 相关：反序列化时 Gson 先创建空对象，再用反射直接给字段赋值。
 * 因此需要无参构造方法，字段名与 JSON 键名不一致时要用 @SerializedName 标注。</p>
 */
public class Question {

    /** 编号：long 类型，用 1L 这样的字面量创建 */
    private long id;

    /** 标签（科目/知识点），例如：数学、英语、Java */
    private String tag;

    /** 题干 */
    private String content;

    /** 正确答案 */
    private String answer;

    /**
     * 做错次数：由 addWrongOnce() 递增。
     *
     * <p>JSON 中的键是下划线风格的 wrong_count，与 Java 字段名 wrongCount 不一致，
     * 所以用 @SerializedName 建立映射：
     * value     —— 序列化时输出的键名；
     * alternate —— 反序列化时额外兼容的旧键名。
     * 注意 Gson 是反射直接写字段的，注解必须加在字段上，加在 getter/setter 上无效。</p>
     */
    @SerializedName(value = "wrong_count", alternate = {"wrongCount"})
    private int wrongCount;

    /**
     * 无参构造方法：Gson 反序列化时使用。
     * 缺少它时 Gson 会退化为 Unsafe 方式绕过构造器，能跑但不推荐。
     */
    public Question() {
    }

    /**
     * 四参构造方法：id、tag、content、answer。
     * wrongCount 不接收参数，直接初始化为 1（第一次做错记为 1 次）。
     * 注意：fromJson 不会调用这个构造方法，反序列化时 wrongCount 以 JSON 中的值为准。
     */
    public Question(long id, String tag, String content, String answer) {
        this.id = id;
        this.tag = tag;
        this.content = content;
        this.answer = answer;
        this.wrongCount = 1; // 题目要求：默认初始化为 1
    }

    // ---------------- getter / setter ----------------
    // 字段都是 private，外部只能通过方法读写，保证数据不被随意改动。
    // setter 主要给 Gson 之外的场景（手工组装对象、将来接 Web 框架）使用。

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public int getWrongCount() {
        return wrongCount;
    }

    public void setWrongCount(int wrongCount) {
        this.wrongCount = wrongCount;
    }

    /** 又做错一次：把错题次数加 1。这是实体上唯一的行为方法。 */
    public void addWrongOnce() {
        wrongCount = wrongCount + 1;
    }

    /**
     * 重写 toString：打印对象时自动调用。
     * 输出格式：编号 [标签] 题干（错 n 次）
     */
    @Override
    public String toString() {
        return id + " [" + tag + "] " + content + "（错 " + wrongCount + " 次）";
    }

    /**
     * 临时 main 方法：只用来验证 toString 的输出，验证完可以删掉。
     * 正式代码里 entity 不应该有 main，也不该出现 System.out。
     */
    public static void main(String[] args) {
        Question q = new Question(1L, "数学", "1 + 1 = ?", "2");

        // 刚创建时 wrongCount 应该是 1
        System.out.println(q);

        // 再做错一次，应该变成 2
        q.addWrongOnce();
        System.out.println(q);
    }
}
