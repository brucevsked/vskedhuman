package com.vsked.human;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 编译期符号表：变量名 → 不可变DNA序列
 * DnaSequence 不可变，因此符号可被多处安全共享。
 */
public class SymbolTable {
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final Map<String, DnaSequence> symbols = new LinkedHashMap<>();
    private final Map<String, Boolean> signals = new LinkedHashMap<>();

    /** 定义或覆盖符号 */
    public void define(String name, DnaSequence sequence) {
        checkName(name);
        Objects.requireNonNull(sequence, "序列不能为 null");
        symbols.put(name, sequence);
    }

    /** 定义常量符号，已存在则报错 */
    public void defineConstant(String name, DnaSequence sequence) {
        checkName(name);
        if (symbols.containsKey(name)) {
            throw new CompileException("符号重复定义: " + name);
        }
        define(name, sequence);
    }

    /** 解析符号，未定义则抛编译异常 */
    public DnaSequence resolve(String name) {
        DnaSequence seq = symbols.get(name);
        if (seq == null) {
            throw new CompileException("未定义符号: " + name);
        }
        return seq;
    }

    public boolean has(String name) {
        return symbols.containsKey(name);
    }

    public int size() {
        return symbols.size();
    }

    /** 只读快照 */
    public Map<String, DnaSequence> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(symbols));
    }

    /** 设置布尔信号，供条件执行指令使用 */
    public void setSignal(String name, boolean value) {
        checkName(name);
        signals.put(name, value);
    }

    public boolean hasSignal(String name) {
        return signals.containsKey(name);
    }

    /** 读取布尔信号，未定义或为 false 返回 false */
    public boolean isSignalOn(String name) {
        return Boolean.TRUE.equals(signals.get(name));
    }

    private static void checkName(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new CompileException("非法符号名: " + name);
        }
    }
}
