package com.zry.wrongbook.repository;

/**
 * 数据访问异常。
 *
 * <p>JDBC 的 SQLException 是受检异常，如果让它一层层往外抛，
 * ui 层每个方法都要写 try/catch。这里统一包成运行时异常，
 * 由最外层的入口负责打印友好提示，业务代码保持干净。</p>
 */
public class WrongBookDataException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public WrongBookDataException(String message, Throwable cause) {
        super(message, cause);
    }

    public WrongBookDataException(String message) {
        super(message);
    }
}
