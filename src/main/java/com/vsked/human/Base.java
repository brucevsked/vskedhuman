package com.vsked.human;

/**
 * DNA碱基的4进制枚举：A=00, C=01, G=10, T=11
 */
public enum Base {
    A(0b00), C(0b01), G(0b10), T(0b11);

    /** 每个碱基占2比特 */
    public static final int BITS = 2;
    /** 2比特掩码 */
    public static final int MASK = 0b11;

    private final int bits;

    Base(int bits) {
        this.bits = bits;
    }

    public int getBits() {
        return bits;
    }

    /** 2比特编码 → 碱基 */
    public static Base fromBits(int bits) {
        if ((bits & ~MASK) != 0) {
            throw new IllegalArgumentException("非法碱基编码: " + bits);
        }
        return values()[bits];
    }

    /** 字符 → 碱基（大小写不敏感） */
    public static Base fromChar(char c) {
        return switch (Character.toUpperCase(c)) {
            case 'A' -> A;
            case 'C' -> C;
            case 'G' -> G;
            case 'T' -> T;
            default -> throw new IllegalArgumentException("非法碱基字符: " + c);
        };
    }

    /** 互补配对：恰好是按位取反 (00↔11, 01↔10) */
    public Base complement() {
        return fromBits(bits ^ MASK);
    }

    /** 是否属于GC碱基 */
    public boolean isGc() {
        return this == G || this == C;
    }
}
