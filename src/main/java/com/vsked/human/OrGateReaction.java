package com.vsked.human;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 带浓度的 OR 门链置换模型：两条并行路径，任一输入均可释放输出链。
 * <p>InputA + Gate --k1--> Output + WasteA
 * <p>InputB + Gate --k2--> Output + WasteB
 */
public record OrGateReaction(DnaSequence gate, DnaSequence inputA, DnaSequence inputB,
                             DnaSequence output, double k1, double k2) implements LogicGateReaction {
    public record State(double gateNm, double inputANm, double inputBNm, double outputNm) {
    }

    public OrGateReaction {
        Objects.requireNonNull(gate, "gate 链不能为 null");
        Objects.requireNonNull(inputA, "inputA 链不能为 null");
        Objects.requireNonNull(inputB, "inputB 链不能为 null");
        Objects.requireNonNull(output, "output 链不能为 null");
        if (k1 <= 0 || k2 <= 0) {
            throw new IllegalArgumentException("速率常数必须为正数");
        }
        checkStructure(gate, inputA, inputB, output);
    }

    public static OrGateReaction standard() {
        return standard(0.02, 0.02);
    }

    public static OrGateReaction standard(double k1, double k2) {
        return new OrGateReaction(GateStrands.orGate(), GateStrands.orInputA(),
                GateStrands.orInputB(), GateStrands.orOutput(), k1, k2);
    }

    public static OrGateReaction fromLibrary(GeneLibrary genes) {
        Objects.requireNonNull(genes, "基因库不能为 null");
        return new OrGateReaction(genes.get("OR_GATE"), genes.get("OR_INPUT_A"),
                genes.get("OR_INPUT_B"), genes.get("OR_OUTPUT"), 0.02, 0.02);
    }

    public static OrGateReaction fromCompiled(DnaSequence compiled) {
        Objects.requireNonNull(compiled, "编译产物不能为 null");
        DnaSequence gate = GateStrands.extract(compiled, GateStrands.orGate(), "OR_GATE");
        DnaSequence inputA = GateStrands.extract(compiled, GateStrands.orInputA(), "OR_INPUT_A");
        DnaSequence inputB = GateStrands.extract(compiled, GateStrands.orInputB(), "OR_INPUT_B");
        DnaSequence output = GateStrands.extract(compiled, GateStrands.orOutput(), "OR_OUTPUT");
        return new OrGateReaction(gate, inputA, inputB, output, 0.02, 0.02);
    }

    private static void checkStructure(DnaSequence gate, DnaSequence inputA,
                                       DnaSequence inputB, DnaSequence output) {
        DnaSequence domainA = new DnaSequence(GateStrands.OR_DOMAIN_A);
        DnaSequence domainB = new DnaSequence(GateStrands.OR_DOMAIN_B);
        if (!inputA.contains(domainA) || !gate.contains(domainA.complement())
                || !gate.contains(output.complement())) {
            throw new IllegalArgumentException("OR 门结构非法：InputA 与 Gate/Output 缺少互补结合域");
        }
        if (!inputB.contains(domainB) || !gate.contains(domainB.complement())) {
            throw new IllegalArgumentException("OR 门结构非法：InputB 与 Gate 缺少互补结合域");
        }
    }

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
        double g = gateNm, a = inputANm, b = inputBNm, o = 0;
        trace.add(new State(g, a, b, o));
        for (int step = 1; step <= steps; step++) {
            double r1 = k1 * a * g;
            double r2 = k2 * b * g;
            g = Math.max(0, g - (r1 + r2) * h);
            a = Math.max(0, a - r1 * h);
            b = Math.max(0, b - r2 * h);
            o = Math.max(0, o + (r1 + r2) * h);
            trace.add(new State(g, a, b, o));
        }
        return trace;
    }

    public State finalState(double inputANm, double inputBNm, double gateNm,
                            double durationSec, double dtSec) {
        List<State> trace = simulate(inputANm, inputBNm, gateNm, durationSec, dtSec);
        return trace.get(trace.size() - 1);
    }

    @Override
    public String type() {
        return "OR";
    }

    @Override
    public double outputAt(double inputANm, double inputBNm, double gateNm, double durationSec) {
        return finalState(inputANm, inputBNm, gateNm, durationSec, 0.1).outputNm();
    }
}
