package com.zry.wrongbook.service;

/**
 * AI 讲解调用失败时抛出的运行时异常。
 *
 * <p>继承 RuntimeException 而不是 Exception：讲解失败不该逼着调用方写 try-catch，
 * 菜单里可以选择“打不出讲解就提示一下，程序继续跑”。需要处理时再 catch 即可，
 * 比如 {@code AiExplainDemo} 里演示的“失败后回退到 Mock”。</p>
 */
public class AiServiceException extends RuntimeException {

    public AiServiceException(String message) {
        super(message);
    }

    public AiServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
