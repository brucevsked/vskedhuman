package com.vsked.human;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 带浓度的 NOT 门链置换模型：输入链与门链结合并封存输出，输入浓度越高输出越低。
 * <p>Input + Gate --k--> Sequestration（输出链释放受抑）
 * <p>输出浓度 = gateNm * exp(-k * input * t)，无输入时输出达到门链浓度（激活）。
 */
public record NotGateReaction(DnaSequence gate, DnaSequence input, DnaSequence output, double k)
        implements LogicGateReaction {
    public record State(double gateNm, double inputNm, double outputNm) {
    }

    public NotGateReaction {
        Objects.requireNonNull(gate, "gate 链不能为 null");
        Objects.requireNonNull(input, "input 链不能为 null");
        Objects.requireNonNull(output, "output 链不能为 null");
        if (k <= 0) {
            throw new IllegalArgumentException("速率常数必须为正数");
        }
        checkStructure(gate, input, output);
    }

    public static NotGateReaction standard() {
        return standard(0.02);
    }

    public static NotGateReaction standard(double k) {
        return new NotGateReaction(GateStrands.notGate(), GateStrands.notInput(),
                GateStrands.notOutput(), k);
    }

    public static NotGateReaction fromLibrary(GeneLibrary genes) {
        Objects.requireNonNull(genes, "基因库不能为 null");
        return new NotGateReaction(genes.get("NOT_GATE"), genes.get("NOT_INPUT"),
                genes.get("NOT_OUTPUT"), 0.02);
    }

    public static NotGateReaction fromCompiled(DnaSequence compiled) {
        Objects.requireNonNull(compiled, "编译产物不能为 null");
        DnaSequence gate = GateStrands.extract(compiled, GateStrands.notGate(), "NOT_GATE");
        DnaSequence input = GateStrands.extract(compiled, GateStrands.notInput(), "NOT_INPUT");
        DnaSequence output = GateStrands.extract(compiled, GateStrands.notOutput(), "NOT_OUTPUT");
        return new NotGateReaction(gate, input, output, 0.02);
    }

    private static void checkStructure(DnaSequence gate, DnaSequence input, DnaSequence output) {
        DnaSequence domain = new DnaSequence(GateStrands.NOT_DOMAIN);
        if (!input.contains(domain) || !gate.contains(domain.complement())
                || !gate.contains(output.complement())) {
            throw new IllegalArgumentException("NOT 门结构非法：Input 与 Gate/Output 缺少互补结合域");
        }
    }

    public List<State> simulate(double inputNm, double gateNm, double durationSec, double dtSec) {
        if (inputNm < 0 || gateNm < 0 || durationSec < 0 || dtSec <= 0) {
            throw new IllegalArgumentException("浓度与时间参数不能为负，步长必须为正");
        }
        double safeDt = Math.min(dtSec, 0.1 / Math.max(k * inputNm, 1e-9));
        int steps = Math.max(1, (int) Math.ceil(durationSec / safeDt));
        double h = durationSec / steps;

        List<State> trace = new ArrayList<>();
        double out = gateNm;
        trace.add(new State(gateNm, inputNm, out));
        for (int step = 1; step <= steps; step++) {
            out = Math.max(0, out - k * inputNm * out * h);
            trace.add(new State(gateNm, inputNm, out));
        }
        return trace;
    }

    public State finalState(double inputNm, double gateNm, double durationSec, double dtSec) {
        List<State> trace = simulate(inputNm, gateNm, durationSec, dtSec);
        return trace.get(trace.size() - 1);
    }

    @Override
    public String type() {
        return "NOT";
    }

    @Override
    public double outputAt(double inputANm, double inputBNm, double gateNm, double durationSec) {
        return finalState(inputANm, gateNm, durationSec, 0.1).outputNm();
    }
}
