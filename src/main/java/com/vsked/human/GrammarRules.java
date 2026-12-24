package com.vsked.human;

import java.util.Objects;

/**
 * 语法规则：生物约束检查器
 */
public class GrammarRules {

    /** 检查GC含量（真实DNA要求约40%-60%） */
    public boolean checkGcContent(DnaSequence seq, double min, double max) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (seq.isEmpty()) {
            return min <= 0 && max >= 0;
        }
        int gc = 0;
        for (int i = 0; i < seq.length(); i++) {
            if (seq.getBase(i).isGc()) gc++;
        }
        double ratio = (double) gc / seq.length();
        return ratio >= min && ratio <= max;
    }

    /** 检查同聚物（连续相同碱基不得超过 maxLength） */
    public boolean checkHomopolymer(DnaSequence seq, int maxLength) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (maxLength < 1) {
            return false;
        }
        int run = seq.isEmpty() ? 0 : 1;
        for (int i = 1; i < seq.length(); i++) {
            if (seq.getBase(i) == seq.getBase(i - 1)) {
                if (++run > maxLength) return false;
            } else {
                run = 1;
            }
        }
        return true;
    }

    /** 简单的发夹结构检查：回文序列检测（可先做简化版） */
    public boolean checkPalindrome(DnaSequence seq, int stemLen) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (stemLen < 1) {
            return false;
        }
        // 检查是否存在长度>=2*stemLen的反向互补回文
        for (int i = 0; i + 2 * stemLen <= seq.length(); i++) {
            boolean isPal = true;
            for (int j = 0; j < stemLen; j++) {
                if (seq.getBase(i + j) !=
                        seq.getBase(i + 2 * stemLen - 1 - j).complement()) {
                    isPal = false;
                    break;
                }
            }
            if (isPal) return false; // 发现发夹，非法
        }
        return true;
    }
}
