package com.vsked.human;

import java.util.Objects;

/**
 * "单词"：具有特定功能的DNA元件
 */
public class BioWord {
    private final String name;        // 如 "PROMOTER_T7"
    private final DnaSequence sequence;
    private final String semantics;   // 语义描述

    public BioWord(String name, String sequence, String semantics) {
        this.name = Objects.requireNonNull(name, "元件名不能为 null");
        this.sequence = new DnaSequence(Objects.requireNonNull(sequence, "元件序列不能为 null"));
        this.semantics = semantics == null ? "" : semantics;
    }

    public String getName() {
        return name;
    }

    public DnaSequence getSequence() {
        return sequence;
    }

    public String getSemantics() {
        return semantics;
    }

    @Override
    public String toString() {
        return name + "(" + sequence + ")";
    }
}
