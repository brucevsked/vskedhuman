package com.vsked.human;

/** 一条约束检查结果 */
public record ConstraintViolation(String rule, ConstraintLevel level, String message) {
    public ConstraintViolation {
        if (rule == null || level == null || message == null) {
            throw new IllegalArgumentException("违规记录字段不能为 null");
        }
    }
}
