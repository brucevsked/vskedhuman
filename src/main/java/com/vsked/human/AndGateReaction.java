package com.vsked.human;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 带浓度的 AND 门链置换模型（简化质量作用动力学）。
 * <p>两步串联链置换：
 * <pre>
 *   InputA + Gate        --k1--> Intermediate + WasteA
 *   Intermediate + InputB --k2--> Output + WasteB
 * </pre>
 * <p>只有 InputA 与 InputB 同时存在，Output 才会释放；任一输入为 0 则 Output 恒为 0。
 * <p>浓度单位 nM，速率常数单位 nM^-1·s^-1，时间单位 s。
 */
public record AndGateReaction(DnaSequence gate, DnaSequence inputA, DnaSequence inputB,
                              DnaSequence intermediate, DnaSequence output,
                              double k1, double k2) implements LogicGateReaction {
    public static final String TOEHOOLD_A = GateStrands.AND_TOEHOOLD_A;
    public static final String DOMAIN_A = GateStrands.AND_DOMAIN_A;
    public static final String TOEHOOLD_B = GateStrands.AND_TOEHOOLD_B;
    public static final String DOMAIN_B = GateStrands.AND_DOMAIN_B;
    public static final String OUTPUT_DOMAIN = GateStrands.AND_OUTPUT_DOMAIN;

    /** 各物种浓度快照（nM） */
    public record State(double gateNm, double inputANm, double inputBNm,
                        double intermediateNm, double outputNm) {
    }

    public AndGateReaction {
        Objects.requireNonNull(gate, "gate 链不能为 null");
        Objects.requireNonNull(inputA, "inputA 链不能为 null");
        Objects.requireNonNull(inputB, "inputB 链不能为 null");
        Objects.requireNonNull(intermediate, "intermediate 链不能为 null");
        Objects.requireNonNull(output, "output 链不能为 null");
        if (k1 <= 0 || k2 <= 0) {
            throw new IllegalArgumentException("速率常数必须为正数");
        }
        checkStructure(gate, inputA, inputB, intermediate, output);
    }

    /** 标准 AND 门：各功能域之间的互补关系完全由 DnaSequence.complement() 生成 */
    public static AndGateReaction standard() {
        return standard(0.02, 0.02);
    }

    public static AndGateReaction standard(double k1, double k2) {
        return new AndGateReaction(GateStrands.andGate(), GateStrands.andInputA(),
                GateStrands.andInputB(), GateStrands.andIntermediate(),
                GateStrands.andOutput(), k1, k2);
    }

    /** 从基因库读取门链构造反应，保证与编译产物同源 */
    public static AndGateReaction fromLibrary(GeneLibrary genes) {
        Objects.requireNonNull(genes, "基因库不能为 null");
        return new AndGateReaction(genes.get("AND_GATE"), genes.get("AND_INPUT_A"),
                genes.get("AND_INPUT_B"), genes.get("AND_INTERMEDIATE"),
                genes.get("AND_OUTPUT"), 0.02, 0.02);
    }

    /** 从编译产物中按序列定位并提取门链，模拟真正读取编译出的 DNA */
    public static AndGateReaction fromCompiled(DnaSequence compiled) {
        Objects.requireNonNull(compiled, "编译产物不能为 null");
        DnaSequence gate = GateStrands.extract(compiled, GateStrands.andGate(), "AND_GATE");
        DnaSequence inputA = GateStrands.extract(compiled, GateStrands.andInputA(), "AND_INPUT_A");
        DnaSequence inputB = GateStrands.extract(compiled, GateStrands.andInputB(), "AND_INPUT_B");
        DnaSequence intermediate = GateStrands.extract(compiled, GateStrands.andIntermediate(), "AND_INTERMEDIATE");
        DnaSequence output = GateStrands.extract(compiled, GateStrands.andOutput(), "AND_OUTPUT");
        return new AndGateReaction(gate, inputA, inputB, intermediate, output, 0.02, 0.02);
    }

    /** 校验链置换位点确实存在互补配对 */
    private static void checkStructure(DnaSequence gate, DnaSequence inputA, DnaSequence inputB,
                                       DnaSequence intermediate, DnaSequence output) {
        DnaSequence domainA = new DnaSequence(DOMAIN_A);
        DnaSequence domainB = new DnaSequence(DOMAIN_B);
        if (!inputA.contains(domainA) || !gate.contains(domainA.complement())) {
            throw new IllegalArgumentException("AND 门结构非法：InputA 与 Gate 缺少互补结合域");
        }
        if (!inputB.contains(domainB) || !gate.contains(domainB.complement())
                || !intermediate.contains(domainB.complement())) {
            throw new IllegalArgumentException("AND 门结构非法：InputB 与中间链缺少互补结合域");
        }
        if (!gate.contains(output.complement()) || !intermediate.contains(output.complement())) {
            throw new IllegalArgumentException("AND 门结构非法：缺少输出链互补域");
        }
    }

    /** 按质量作用动力学积分，返回时间序列（含 t=0） */
    public List<State> simulate(double inputANm, double inputBNm, double gateNm,
                                double durationSec, double dtSec) {
        if (inputANm < 0 || inputBNm < 0 || gateNm < 0 || durationSec < 0 || dtSec <= 0) {
            throw new IllegalArgumentException("浓度与时间参数不能为负，步长必须为正");
        }
        double maxConc = Math.max(gateNm, Math.max(inputANm, inputBNm));
        double safeDt = Math.min(dtSec, 0.1 / Math.max(Math.max(k1, k2) * maxConc, 1e-9));
        int steps = Math.max(1, (int) Math.ceil(durationSec / safeDt));
        double h = durationSec / steps;

        List<State> trace = new ArrayList<>();
        double g = gateNm, a = inputANm, b = inputBNm, i = 0, o = 0;
        trace.add(new State(g, a, b, i, o));
        for (int step = 1; step <= steps; step++) {
            double r1 = k1 * a * g;
            double r2 = k2 * b * i;
            g = Math.max(0, g - r1 * h);
            a = Math.max(0, a - r1 * h);
            i = Math.max(0, i + (r1 - r2) * h);
            b = Math.max(0, b - r2 * h);
            o = Math.max(0, o + r2 * h);
            trace.add(new State(g, a, b, i, o));
        }
        return trace;
    }

    public State finalState(double inputANm, double inputBNm, double gateNm,
                            double durationSec, double dtSec) {
        List<State> trace = simulate(inputANm, inputBNm, gateNm, durationSec, dtSec);
        return trace.get(trace.size() - 1);
    }

    /** AND 逻辑判定：输出浓度达到 gateNm * thresholdRatio 视为激活 */
    public boolean evaluate(double inputANm, double inputBNm, double gateNm, double durationSec) {
        return evaluate(inputANm, inputBNm, gateNm, durationSec, 0.5);
    }

    public boolean evaluate(double inputANm, double inputBNm, double gateNm,
                            double durationSec, double thresholdRatio) {
        State end = finalState(inputANm, inputBNm, gateNm, durationSec, 0.1);
        return end.outputNm() >= gateNm * thresholdRatio;
    }

    @Override
    public String type() {
        return "AND";
    }

    @Override
    public double outputAt(double inputANm, double inputBNm, double gateNm, double durationSec) {
        return finalState(inputANm, inputBNm, gateNm, durationSec, 0.1).outputNm();
    }
}
