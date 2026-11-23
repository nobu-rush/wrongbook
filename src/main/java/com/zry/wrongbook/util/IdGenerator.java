package com.zry.wrongbook.util;

/**
 * 编号生成器（util 层）。
 *
 * <p>职责：放和业务无关的小工具，给所有层共用。
 * util 类一般写成 final，方法写成 static，并且不允许 new 出对象。</p>
 */
public final class IdGenerator {

    /** 当前已经发到多少号；static 表示整个程序共用这一份 */
    private static long current = 0;

    /** 私有构造方法：防止 new IdGenerator()，工具类不需要实例 */
    private IdGenerator() {
    }

    /**
     * 取下一个编号，从 1 开始。
     * 加 synchronized 是为了以后多线程调用时也不会发出重复编号。
     */
    public static synchronized long nextId() {
        current = current + 1;
        return current;
    }
}