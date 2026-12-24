package com.vsked.human;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

public class ReactionSimulator {

    /**
     * 模拟两条链的杂交：找最长互补匹配区
     */
    public int simulateHybridization(DnaSequence strand1, DnaSequence strand2) {
        DnaSequence rc2 = strand2.reverseComplement();
        int maxMatch = 0;
        // 简单滑动窗口匹配（实际可优化为位并行算法）
        for (int i = 0; i < strand1.length(); i++) {
            for (int j = 0; j < rc2.length(); j++) {
                int match = 0;
                while (i + match < strand1.length()
                        && j + match < rc2.length()
                        && strand1.getBase(i + match) == rc2.getBase(j + match)) {
                    match++;
                }
                if (match > maxMatch) {
                    maxMatch = match;
                }
            }
        }
        return maxMatch; // 匹配长度越长，结合越稳定
    }

    /** 模拟 AND 门链置换，返回最终输出浓度（nM） */
    public double simulateAndGate(AndGateReaction gate, double inputANm, double inputBNm,
                                  double gateNm, double durationSec) {
        return gate.finalState(inputANm, inputBNm, gateNm, durationSec, 0.1).outputNm();
    }

    /** 从编译产物中直接提取门链并模拟，保证模拟读取的就是编译出的 DNA */
    public double simulateCompiledGate(DnaSequence compiled, String gateType,
                                       double inputANm, double inputBNm,
                                       double gateNm, double durationSec) {
        LogicGateReaction gate = switch (gateType.toUpperCase()) {
            case "AND" -> AndGateReaction.fromCompiled(compiled);
            case "OR" -> OrGateReaction.fromCompiled(compiled);
            case "NOT" -> NotGateReaction.fromCompiled(compiled);
            default -> throw new CompileException("不支持的逻辑门: " + gateType);
        };
        return gate.outputAt(inputANm, inputBNm, gateNm, durationSec);
    }

    public static void main(String[] args) throws IOException {
        // 阶段 1：核心数据层
        DnaSequence seq = new DnaSequence("ACGTACGTACGTACGTACGTACGTACGTACGTACGT");
        System.out.println("原始序列: " + seq);
        System.out.println("同序互补: " + seq.complement());
        System.out.println("反向互补: " + seq.reverseComplement());
        System.out.println("双链回环一致: " + seq.reverseComplement().reverseComplement().equals(seq));
        long[] words = seq.toWords();
        System.out.println("打包字数量: " + words.length + ", word[0]=0x" + Long.toHexString(words[0]));
        System.out.println("从打包字还原: " + DnaSequence.fromWords(words, seq.length()).equals(seq));
        byte[] bytes = seq.toBytes();
        System.out.println("紧凑字节长度: " + bytes.length + ", 还原: " + DnaSequence.fromBytes(bytes, seq.length()).equals(seq));
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        seq.writeTo(new DataOutputStream(baos));
        System.out.println("从数据流还原: " + DnaSequence.readFrom(
                new DataInputStream(new ByteArrayInputStream(baos.toByteArray()))).equals(seq));

        // 阶段 2/3/4：符号表 + 真实基因 + 分级约束 + 可组合布尔电路
        DnaCompiler compiler = new DnaCompiler();
        List<BioInstruction> program = List.of(
                new BioInstruction("ASSIGN(MY_GENE, EGFP_NTERM)"),
                new BioInstruction("TRANSCRIBE(MY_GENE)"),
                new BioInstruction("LOGIC_AND(EGFP_NTERM, EGFP_NTERM)"),
                new BioInstruction("EVAL_SIGNAL(GENE_ON, 10, 20, 20, 60)"),
                new BioInstruction("IF(GENE_ON, EGFP_NTERM)")
        );
        CompileResult compiled = compiler.compileWithReport(program);
        System.out.println("编译产物长度: " + compiled.sequence().length());
        System.out.println("编译约束报告: " + compiled.report());
        System.out.println("信号 GENE_ON=" + compiler.getSymbols().isSignalOn("GENE_ON"));
        System.out.println("与互补链最长杂交: "
                + new ReactionSimulator().simulateHybridization(
                compiled.sequence(), compiled.sequence().reverseComplement()));

        // 从最终编译产物直接读取门链并模拟真值表
        ReactionSimulator sim = new ReactionSimulator();
        double gateNm = 10.0, inputNm = 20.0;
        System.out.printf("从编译产物模拟 AND 门(门链=%.0fnM, 输入=%.0fnM, 60s):%n", gateNm, inputNm);
        for (double a : new double[]{0, inputNm}) {
            for (double b : new double[]{0, inputNm}) {
                double out = sim.simulateCompiledGate(
                        compiled.sequence(), "AND", a, b, gateNm, 60.0);
                System.out.printf("  A=%.0f, B=%.0f -> Output=%.2f nM%n", a, b, out);
            }
        }
    }
}
