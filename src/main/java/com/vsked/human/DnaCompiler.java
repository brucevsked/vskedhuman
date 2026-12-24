package com.vsked.human;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * DNA编译器：指令 → DNA序列
 */
public class DnaCompiler {
    private final Map<String, BioWord> wordLibrary = new HashMap<>();
    private final GrammarRules rules = new GrammarRules();

    public DnaCompiler() {
        registerWords();
    }

    private void registerWords() {
        // 启动子、终止子等真实分子元件（序列节选示意）
        registerWord(new BioWord("PROMOTER_T7", "TAATACGACTCACTATA", "启动转录"));
        registerWord(new BioWord("TERMINATOR_STD", "TGCAATTT", "终止转录"));
        // 示例基因与逻辑门元件
        registerWord(new BioWord("GFP_SEQUENCE", "ATGGCTAGCGGTGCTACCGTT", "绿色荧光蛋白编码区（示意片段）"));
        registerWord(new BioWord("GATE_AND", "GCTAGCTAGGCTAGCTA", "双输入AND逻辑门（示意元件）"));
    }

    /** 注册自定义元件，扩展单词库 */
    public void registerWord(BioWord word) {
        Objects.requireNonNull(word, "元件不能为 null");
        wordLibrary.put(word.getName(), word);
    }

    public BioWord getWord(String name) {
        return wordLibrary.get(name);
    }

    /**
     * 编译核心：将指令列表翻译成DNA序列
     */
    public DnaSequence compile(List<BioInstruction> program) {
        Objects.requireNonNull(program, "程序不能为 null");
        DnaSequence result = DnaSequence.empty();
        for (BioInstruction ins : program) {
            DnaSequence frag = translate(ins);
            // 编译期"语法检查"——相当于编译器的静态分析
            validate(frag, ins);
            result = result.concat(frag);
        }
        return result;
    }

    private DnaSequence translate(BioInstruction ins) {
        switch (ins.getOpcode()) {
            case "TRANSCRIBE": {
                ins.requireOperandCount(1);
                return wordLibrary.get("PROMOTER_T7").getSequence()
                        .concat(resolveSequence(ins.getOperands().get(0)))
                        .concat(wordLibrary.get("TERMINATOR_STD").getSequence());
            }
            case "LOGIC_AND":
                return compileLogicGate(ins, "AND");
            default:
                throw new CompileException("未知指令: " + ins.getOpcode());
        }
    }

    /** 操作数既可以是单词库中的元件名，也可以是直接给出的碱基序列 */
    private DnaSequence resolveSequence(String operand) {
        BioWord word = wordLibrary.get(operand);
        return word != null ? word.getSequence() : new DnaSequence(operand);
    }

    private DnaSequence compileLogicGate(BioInstruction ins, String gateType) {
        ins.requireOperandCount(2);
        BioWord gate = wordLibrary.get("GATE_" + gateType);
        if (gate == null) {
            throw new CompileException("未注册逻辑门元件: GATE_" + gateType);
        }
        return wordLibrary.get("PROMOTER_T7").getSequence()
                .concat(resolveSequence(ins.getOperands().get(0)))
                .concat(gate.getSequence())
                .concat(resolveSequence(ins.getOperands().get(1)))
                .concat(wordLibrary.get("TERMINATOR_STD").getSequence());
    }

    private void validate(DnaSequence seq, BioInstruction ins) {
        if (!rules.checkGcContent(seq, 0.4, 0.6))
            System.err.println("警告[" + ins.getOpcode() + "]: GC含量异常");
        if (!rules.checkHomopolymer(seq, 4))
            throw new CompileException("同聚物过长: " + ins.getOpcode());
        if (!rules.checkPalindrome(seq, 6))
            throw new CompileException("存在发夹结构: " + ins.getOpcode());
    }
}
