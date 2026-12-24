package com.vsked.human;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * DNA编译器：高级指令 → DNA序列（v0.4）
 * <p>支持符号表、真实基因库、AND/OR/NOT 逻辑门、最小条件执行，
 * 以及元件级校验 + 豁免表 + 跨片段边界检查。
 */
public class DnaCompiler {
    private final SymbolTable symbols = new SymbolTable();
    private final GeneLibrary genes = new GeneLibrary();
    private final GrammarRules rules = new GrammarRules();
    private final ConstraintPolicy policy;
    private final ExemptionTable exemptions;
    private LogicGateReaction lastLogicGate;
    private AndGateReaction lastAndGate;
    private ValidationReport lastReport = new ValidationReport();

    public DnaCompiler() {
        this(ConstraintPolicy.defaultPolicy(), ExemptionTable.defaultTable());
    }

    public DnaCompiler(ConstraintPolicy policy) {
        this(policy, ExemptionTable.defaultTable());
    }

    public DnaCompiler(ConstraintPolicy policy, ExemptionTable exemptions) {
        this.policy = Objects.requireNonNull(policy, "约束策略不能为 null");
        this.exemptions = Objects.requireNonNull(exemptions, "豁免表不能为 null");
        // 将内置元件同时暴露为编译期符号，便于直接引用
        for (var entry : genes.snapshot().entrySet()) {
            symbols.defineConstant(entry.getKey(), entry.getValue());
        }
    }

    public SymbolTable getSymbols() { return symbols; }
    public GeneLibrary getGenes() { return genes; }
    public ConstraintPolicy getPolicy() { return policy; }
    public ExemptionTable getExemptions() { return exemptions; }
    public LogicGateReaction getLastLogicGate() { return lastLogicGate; }
    public AndGateReaction getLastAndGate() { return lastAndGate; }
    public ValidationReport getLastReport() { return lastReport; }

    /**
     * 编译核心：将指令列表翻译成DNA序列。
     * 仅 ERROR 级约束阻断编译，WARNING/INFO 记入报告。
     */
    public DnaSequence compile(List<BioInstruction> program) {
        return compileWithReport(program).sequence();
    }

    /** 编译并返回完整报告 */
    public CompileResult compileWithReport(List<BioInstruction> program) {
        Objects.requireNonNull(program, "程序不能为 null");
        List<AssemblyPart> parts = new ArrayList<>();
        for (BioInstruction ins : program) {
            translate(ins, parts);
        }
        ValidationReport report = rules.validateAssembly(parts, policy, exemptions);
        this.lastReport = report;
        if (report.hasErrors()) {
            throw new CompileException("编译失败，存在 ERROR 级约束违规: " + report.getErrors());
        }
        DnaSequence result = DnaSequence.empty();
        for (AssemblyPart part : parts) {
            result = result.concat(part.sequence());
        }
        return new CompileResult(result, report);
    }

    private void translate(BioInstruction ins, List<AssemblyPart> parts) {
        switch (ins.getOpcode()) {
            case "TRANSCRIBE": {
                ins.requireOperandCount(1);
                emitTranscribe(parts, ins.getOperands().get(0));
                return;
            }
            case "OUTPUT_FLUORESCENT": {
                ins.requireOperandCount(1);
                emit(parts, "T7_PROMOTER", promoter());
                emit(parts, "RBS_SD", rbs());
                emit(parts, ins.getOperands().get(0), resolve(ins.getOperands().get(0)));
                emit(parts, "TERMINATOR_HAIRPIN", terminator());
                return;
            }
            case "ASSIGN": {
                ins.requireOperandCount(2);
                symbols.define(ins.getOperands().get(0), resolve(ins.getOperands().get(1)));
                return;
            }
            case "COMPLEMENT": {
                ins.requireOperandCount(2);
                symbols.define(ins.getOperands().get(0), resolve(ins.getOperands().get(1)).complement());
                return;
            }
            case "REVERSE_COMPLEMENT": {
                ins.requireOperandCount(2);
                symbols.define(ins.getOperands().get(0),
                        resolve(ins.getOperands().get(1)).reverseComplement());
                return;
            }
            case "LOGIC_AND":
                compileGate(ins, "AND", parts);
                return;
            case "LOGIC_OR":
                compileGate(ins, "OR", parts);
                return;
            case "LOGIC_NOT":
                compileGate(ins, "NOT", parts);
                return;
            case "SET_SIGNAL": {
                ins.requireOperandCount(2);
                String value = ins.getOperands().get(1).toUpperCase();
                if (!"ON".equals(value) && !"OFF".equals(value)) {
                    throw new CompileException("信号值必须为 ON 或 OFF: " + value);
                }
                symbols.setSignal(ins.getOperands().get(0), "ON".equals(value));
                return;
            }
            case "EVAL_SIGNAL": {
                ins.requireOperandCount(5);
                if (lastLogicGate == null) {
                    throw new CompileException("EVAL_SIGNAL 之前必须先编译逻辑门");
                }
                double gateNm = Double.parseDouble(ins.getOperands().get(1));
                double aNm = Double.parseDouble(ins.getOperands().get(2));
                double bNm = Double.parseDouble(ins.getOperands().get(3));
                double durationSec = Double.parseDouble(ins.getOperands().get(4));
                symbols.setSignal(ins.getOperands().get(0),
                        lastLogicGate.evaluate(aNm, bNm, gateNm, durationSec));
                return;
            }
            case "IF": {
                ins.requireOperandCount(2);
                if (symbols.isSignalOn(ins.getOperands().get(0))) {
                    emitTranscribe(parts, ins.getOperands().get(1));
                }
                return;
            }
            default:
                throw new CompileException("未知指令: " + ins.getOpcode());
        }
    }

    private void emitTranscribe(List<AssemblyPart> parts, String operand) {
        emit(parts, "T7_PROMOTER", promoter());
        emit(parts, operand, resolve(operand));
        emit(parts, "TERMINATOR_HAIRPIN", terminator());
    }

    private void emit(List<AssemblyPart> parts, String name, DnaSequence sequence) {
        if (!sequence.isEmpty()) {
            parts.add(new AssemblyPart(name, sequence));
        }
    }

    /** 操作数优先查符号表，其次查基因库，最后按裸碱基序列解析 */
    private DnaSequence resolve(String operand) {
        if (symbols.has(operand)) {
            return symbols.resolve(operand);
        }
        if (genes.has(operand)) {
            return genes.get(operand);
        }
        return new DnaSequence(operand);
    }

    /** 编译 AND/OR/NOT 门，门链来自基因库并完整嵌入编译产物 */
    private void compileGate(BioInstruction ins, String gateType, List<AssemblyPart> parts) {
        ins.requireOperandCount("NOT".equals(gateType) ? 1 : 2);
        DnaSequence cassette;
        switch (gateType) {
            case "AND": {
                cassette = GateStrands.cassette(genes.get("AND_INPUT_A"), genes.get("AND_GATE"),
                        genes.get("AND_INPUT_B"), genes.get("AND_INTERMEDIATE"), genes.get("AND_OUTPUT"));
                lastAndGate = AndGateReaction.fromCompiled(cassette);
                lastLogicGate = lastAndGate;
                break;
            }
            case "OR": {
                cassette = GateStrands.cassette(genes.get("OR_INPUT_A"), genes.get("OR_GATE"),
                        genes.get("OR_INPUT_B"), genes.get("OR_OUTPUT"));
                lastLogicGate = OrGateReaction.fromCompiled(cassette);
                break;
            }
            case "NOT": {
                cassette = GateStrands.cassette(genes.get("NOT_INPUT"), genes.get("NOT_GATE"),
                        genes.get("NOT_OUTPUT"));
                lastLogicGate = NotGateReaction.fromCompiled(cassette);
                break;
            }
            default:
                throw new CompileException("不支持的逻辑门: " + gateType);
        }
        emit(parts, "T7_PROMOTER", promoter());
        if (ins.getOperands().size() >= 1) {
            emit(parts, ins.getOperands().get(0), resolve(ins.getOperands().get(0)));
        }
        emit(parts, gateType + "_GATE_CASSETTE", cassette);
        if (ins.getOperands().size() >= 2) {
            emit(parts, ins.getOperands().get(1), resolve(ins.getOperands().get(1)));
        }
        emit(parts, "EGFP_NTERM", genes.get("EGFP_NTERM"));
        emit(parts, "TERMINATOR_HAIRPIN", terminator());
    }

    private DnaSequence promoter() { return genes.get("T7_PROMOTER"); }
    private DnaSequence rbs() { return genes.get("RBS_SD"); }
    private DnaSequence terminator() { return genes.get("TERMINATOR_HAIRPIN"); }
}
