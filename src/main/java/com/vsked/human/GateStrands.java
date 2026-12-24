package com.vsked.human;

/**
 * 逻辑门链序列标准定义：AND/OR/NOT 各功能域的唯一来源。
 * GeneLibrary 与编译产物均引用这里的序列，保证模拟读取的就是编译出的 DNA。
 */
public final class GateStrands {
    /** 门盒内分隔各功能链的中性间隔序列 */
    public static final String SPACER = "TATCAC";

    public static final String AND_TOEHOOLD_A = "ACGT";
    public static final String AND_DOMAIN_A = "TGCA";
    public static final String AND_TOEHOOLD_B = "GCTA";
    public static final String AND_DOMAIN_B = "CGAT";
    public static final String AND_OUTPUT_DOMAIN = "GGATCC";

    public static final String OR_TOEHOOLD_A = "ATGC";
    public static final String OR_DOMAIN_A = "CGTA";
    public static final String OR_TOEHOOLD_B = "TACG";
    public static final String OR_DOMAIN_B = "GCAT";
    public static final String OR_OUTPUT_DOMAIN = "CTAGAG";

    public static final String NOT_TOEHOOLD = "GACT";
    public static final String NOT_DOMAIN = "AGTC";
    public static final String NOT_OUTPUT_DOMAIN = "GCTAGC";

    private GateStrands() {
    }

    public static DnaSequence andInputA() {
        return new DnaSequence(AND_TOEHOOLD_A + AND_DOMAIN_A);
    }

    public static DnaSequence andInputB() {
        return new DnaSequence(AND_TOEHOOLD_B + AND_DOMAIN_B);
    }

    public static DnaSequence andGate() {
        return new DnaSequence(AND_DOMAIN_A).complement()
                .concat(new DnaSequence("GATC"))
                .concat(new DnaSequence(AND_DOMAIN_B).complement())
                .concat(new DnaSequence(AND_OUTPUT_DOMAIN).complement());
    }

    public static DnaSequence andIntermediate() {
        return new DnaSequence(AND_DOMAIN_B).complement()
                .concat(new DnaSequence(AND_OUTPUT_DOMAIN).complement());
    }

    public static DnaSequence andOutput() {
        return new DnaSequence(AND_OUTPUT_DOMAIN);
    }

    public static DnaSequence orInputA() {
        return new DnaSequence(OR_TOEHOOLD_A + OR_DOMAIN_A);
    }

    public static DnaSequence orInputB() {
        return new DnaSequence(OR_TOEHOOLD_B + OR_DOMAIN_B);
    }

    public static DnaSequence orGate() {
        return new DnaSequence(OR_DOMAIN_A).complement()
                .concat(new DnaSequence("AGTC"))
                .concat(new DnaSequence(OR_OUTPUT_DOMAIN).complement())
                .concat(new DnaSequence("CTGA"))
                .concat(new DnaSequence(OR_DOMAIN_B).complement());
    }

    public static DnaSequence orOutput() {
        return new DnaSequence(OR_OUTPUT_DOMAIN);
    }

    public static DnaSequence notInput() {
        return new DnaSequence(NOT_TOEHOOLD + NOT_DOMAIN);
    }

    public static DnaSequence notGate() {
        return new DnaSequence(NOT_DOMAIN).complement()
                .concat(new DnaSequence("CTAG"))
                .concat(new DnaSequence(NOT_OUTPUT_DOMAIN).complement());
    }

    public static DnaSequence notOutput() {
        return new DnaSequence(NOT_OUTPUT_DOMAIN);
    }

    /** 将若干链用间隔序列拼成可嵌入编译产物的门盒 */
    public static DnaSequence cassette(DnaSequence... strands) {
        DnaSequence spacer = new DnaSequence(SPACER);
        DnaSequence result = DnaSequence.empty();
        for (int i = 0; i < strands.length; i++) {
            if (i > 0) {
                result = result.concat(spacer);
            }
            result = result.concat(strands[i]);
        }
        return result;
    }

    /** 从编译产物中按序列定位并提取功能链，未找到则抛编译异常 */
    public static DnaSequence extract(DnaSequence compiled, DnaSequence strand, String role) {
        int pos = compiled.indexOf(strand);
        if (pos < 0) {
            throw new CompileException("编译产物缺少门链: " + role);
        }
        return compiled.subSequence(pos, pos + strand.length());
    }
}
