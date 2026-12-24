package com.vsked.human;

/** 编译结果：DNA 序列 + 分级约束检查报告 */
public record CompileResult(DnaSequence sequence, ValidationReport report) {
    public CompileResult {
        if (sequence == null || report == null) {
            throw new IllegalArgumentException("编译结果不能为 null");
        }
    }

    public boolean isOk() {
        return report.isOk();
    }
}
