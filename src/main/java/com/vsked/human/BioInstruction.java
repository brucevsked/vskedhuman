package com.vsked.human;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 高级指令：如 LOGIC_AND(input1, input2)
 */
public class BioInstruction {
    private final String opcode;          // "LOGIC_AND", "OUTPUT_FLUORESCENT"...
    private final List<String> operands;

    public BioInstruction(String line) {
        Objects.requireNonNull(line, "指令不能为 null");
        String text = line.trim();
        int parenStart = text.indexOf('(');
        int parenEnd = text.lastIndexOf(')');
        if (parenStart < 0 || parenEnd < parenStart) {
            throw new CompileException("指令格式错误，应形如 OPCODE(arg1, arg2): " + line);
        }
        this.opcode = text.substring(0, parenStart).trim();
        if (this.opcode.isEmpty()) {
            throw new CompileException("指令缺少操作码: " + line);
        }
        String args = text.substring(parenStart + 1, parenEnd).trim();
        this.operands = args.isEmpty()
                ? List.of()
                : Arrays.stream(args.split(",")).map(String::trim).toList();
        if (this.operands.stream().anyMatch(String::isEmpty)) {
            throw new CompileException("指令存在空操作数: " + line);
        }
    }

    public String getOpcode() {
        return opcode;
    }

    public List<String> getOperands() {
        return operands;
    }

    /** 校验操作数个数 */
    public void requireOperandCount(int expected) {
        if (operands.size() != expected) {
            throw new CompileException(opcode + " 需要 " + expected + " 个操作数，实际为 " + operands.size());
        }
    }
}
