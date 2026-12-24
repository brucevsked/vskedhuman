package com.vsked.human;

/**
 * 编译期异常：指令解析、语法检查或元件缺失时抛出
 */
public class CompileException extends RuntimeException {
    public CompileException(String msg) {
        super(msg);
    }

    public CompileException(String msg, Throwable cause) {
        super(msg, cause);
    }
}
