package com.vsked.human;

import java.util.List;
import java.util.Objects;

/**
 * 语法规则：生物约束检查器
 * <p>既保留单项布尔检查，也提供按 ConstraintPolicy 分级输出 ValidationReport 的入口，
 * 并支持元件级豁免与跨片段边界检查。
 */
public class GrammarRules {

    /** 按策略对序列做全面分级检查 */
    public ValidationReport validate(DnaSequence seq, ConstraintPolicy policy) {
        return validate(seq, policy, null, null);
    }

    public ValidationReport validate(DnaSequence seq) {
        return validate(seq, ConstraintPolicy.defaultPolicy());
    }

    /** 按策略检查，并按豁免表跳过指定元件的规则 */
    public ValidationReport validate(DnaSequence seq, ConstraintPolicy policy,
                                     ExemptionTable exemptions, String elementName) {
        Objects.requireNonNull(seq, "序列不能为 null");
        Objects.requireNonNull(policy, "约束策略不能为 null");
        ValidationReport report = new ValidationReport();
        if (seq.isEmpty()) {
            return report;
        }

        double gc = Thermodynamics.gcContent(seq);
        check(report, "GC含量", gc < policy.getMinGc() || gc > policy.getMaxGc(),
                policy.getGcLevel(), exemptions, elementName,
                String.format("GC=%.1f%%，期望 %.1f%%~%.1f%%",
                        gc * 100, policy.getMinGc() * 100, policy.getMaxGc() * 100));

        int longestRun = longestHomopolymer(seq);
        if (longestRun > policy.getHardHomopolymer()) {
            check(report, "同聚物", true, ConstraintLevel.ERROR, exemptions, elementName,
                    "最长连续相同碱基 " + longestRun + "，超出硬上限 " + policy.getHardHomopolymer());
        } else {
            check(report, "同聚物", longestRun > policy.getMaxHomopolymer(),
                    policy.getHomopolymerLevel(), exemptions, elementName,
                    "最长连续相同碱基 " + longestRun + "，软上限 " + policy.getMaxHomopolymer());
        }

        double hairpinDG = Thermodynamics.hairpinFreeEnergy(seq, policy.getMinHairpinStem());
        check(report, "发夹结构", hairpinDG < 0 && hairpinDG <= policy.getMaxHairpinDG(),
                policy.getHairpinLevel(), exemptions, elementName,
                String.format("最稳定茎环 ΔG=%.2f kcal/mol，阈值 %.2f kcal/mol（茎>=%d）",
                        hairpinDG, policy.getMaxHairpinDG(), policy.getMinHairpinStem()));

        if (seq.length() >= 8) {
            double tm = Thermodynamics.meltingTemperature(
                    seq, policy.getNaM(), policy.getStrandNm());
            check(report, "熔解温度", tm < policy.getMinTmC() || tm > policy.getMaxTmC(),
                    policy.getTmLevel(), exemptions, elementName,
                    String.format("Tm=%.1f℃，期望 %.1f~%.1f℃（Na+=%.0fmM, 链=%.0fnM）",
                            tm, policy.getMinTmC(), policy.getMaxTmC(),
                            policy.getNaM(), policy.getStrandNm()));
        }
        return report;
    }

    /** 元件级校验 + 跨片段边界检查 */
    public ValidationReport validateAssembly(List<AssemblyPart> parts, ConstraintPolicy policy,
                                             ExemptionTable exemptions) {
        Objects.requireNonNull(parts, "元件列表不能为 null");
        ValidationReport report = new ValidationReport();
        for (AssemblyPart part : parts) {
            report.merge(validate(part.sequence(), policy, exemptions, part.name()));
        }
        for (int i = 1; i < parts.size(); i++) {
            report.merge(checkBoundary(parts.get(i - 1).sequence(), parts.get(i).sequence(),
                    policy, parts.get(i - 1).name(), parts.get(i).name()));
        }
        return report;
    }

    /** 检查相邻片段拼接处是否产生新的同聚物或跨边界发夹 */
    public ValidationReport checkBoundary(DnaSequence left, DnaSequence right,
                                          ConstraintPolicy policy, String leftName, String rightName) {
        ValidationReport report = new ValidationReport();
        if (left.isEmpty() || right.isEmpty()) {
            return report;
        }
        String label = leftName + " | " + rightName;
        int crossRun = left.getBase(left.length() - 1) == right.getBase(0)
                ? trailingRun(left) + leadingRun(right) : 0;
        if (crossRun > policy.getHardHomopolymer()) {
            report.add("边界同聚物", ConstraintLevel.ERROR,
                    label + " 拼接处连续相同碱基 " + crossRun + "，超出硬上限 " + policy.getHardHomopolymer());
        } else if (crossRun > policy.getMaxHomopolymer()) {
            report.add("边界同聚物", policy.getHomopolymerLevel(),
                    label + " 拼接处连续相同碱基 " + crossRun + "，软上限 " + policy.getMaxHomopolymer());
        }

        int window = policy.getMinHairpinStem() * 2 + 4;
        DnaSequence joint = left.subSequence(Math.max(0, left.length() - window), left.length())
                .concat(right.subSequence(0, Math.min(window, right.length())));
        double dg = Thermodynamics.hairpinFreeEnergy(joint, policy.getMinHairpinStem());
        if (dg < 0 && dg <= policy.getMaxHairpinDG()) {
            report.add("边界发夹", policy.getHairpinLevel(),
                    String.format("%s 拼接处发夹 ΔG=%.2f kcal/mol", label, dg));
        }
        return report;
    }

    private static void check(ValidationReport report, String rule, boolean violated,
                              ConstraintLevel level, ExemptionTable exemptions,
                              String elementName, String message) {
        if (!violated) {
            return;
        }
        if (exemptions != null && exemptions.isExempt(elementName, rule)) {
            return;
        }
        report.add(rule, level, elementName == null ? message : "[" + elementName + "] " + message);
    }

    private static int trailingRun(DnaSequence seq) {
        Base last = seq.getBase(seq.length() - 1);
        int run = 0;
        for (int i = seq.length() - 1; i >= 0 && seq.getBase(i) == last; i--) {
            run++;
        }
        return run;
    }

    private static int leadingRun(DnaSequence seq) {
        Base first = seq.getBase(0);
        int run = 0;
        for (int i = 0; i < seq.length() && seq.getBase(i) == first; i++) {
            run++;
        }
        return run;
    }

    private static int longestHomopolymer(DnaSequence seq) {
        int max = 1, run = 1;
        for (int i = 1; i < seq.length(); i++) {
            if (seq.getBase(i) == seq.getBase(i - 1)) {
                run++;
                if (run > max) max = run;
            } else {
                run = 1;
            }
        }
        return max;
    }

    /** 检查GC含量（真实DNA要求约40%-60%） */
    public boolean checkGcContent(DnaSequence seq, double min, double max) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (seq.isEmpty()) {
            return min <= 0 && max >= 0;
        }
        double gc = Thermodynamics.gcContent(seq);
        return gc >= min && gc <= max;
    }

    /** 检查同聚物（连续相同碱基不得超过 maxLength） */
    public boolean checkHomopolymer(DnaSequence seq, int maxLength) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (maxLength < 1) {
            return false;
        }
        return seq.isEmpty() || longestHomopolymer(seq) <= maxLength;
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
