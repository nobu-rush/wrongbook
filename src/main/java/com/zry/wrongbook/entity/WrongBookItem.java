package com.zry.wrongbook.entity;

/**
 * 错题实体类（entity 层）。
 *
 * <p>职责：只负责“装数据”，也就是描述一条错题长什么样。
 * 不写业务规则，不碰数据库，也不做界面。其他三层都会用到它。</p>
 */
public class WrongBookItem {

    /** 错题编号，由仓库分配（内存版自增变量 / 数据库 AUTO_INCREMENT） */
    private long id;

    /** 科目，例如：数学、英语 */
    private String subject;

    /** 题目内容 */
    private String question;

    /** 正确答案 */
    private String answer;

    /** 做错次数（本示例录入时为 1） */
    private int wrongCount;

    /** 无参构造方法：很多框架要求有它，初学也建议保留 */
    public WrongBookItem() {
    }

    /** 全参构造方法：创建一条新错题时最常用 */
    public WrongBookItem(long id, String subject, String question, String answer) {
        this.id = id;
        this.subject = subject;
        this.question = question;
        this.answer = answer;
        this.wrongCount = 1;
    }

    // ---------------- getter / setter ----------------
    // private 字段不能让外面直接改，统一通过方法读写，这是封装。

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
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

    /** 打印对象时自动调用，方便在控制台看到内容而不是一串地址 */
    @Override
    public String toString() {
        return "[" + id + "] " + subject + " | 题目：" + question
                + " | 答案：" + answer + " | 做错 " + wrongCount + " 次";
    }
}