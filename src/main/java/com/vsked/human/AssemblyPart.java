package com.vsked.human;

/** 编译产物中的一个具名元件片段，用于元件级校验与豁免 */
public record AssemblyPart(String name, DnaSequence sequence) {
    public AssemblyPart {
        if (name == null || sequence == null) {
            throw new IllegalArgumentException("元件名与序列不能为 null");
        }
    }
}
