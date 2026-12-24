package com.vsked.human;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 编译期约束检查报告：按级别汇总所有违规 */
public class ValidationReport {
    private final List<ConstraintViolation> violations = new ArrayList<>();

    public void add(String rule, ConstraintLevel level, String message) {
        violations.add(new ConstraintViolation(rule, level, message));
    }

    public void add(ConstraintViolation violation) {
        violations.add(violation);
    }

    public void merge(ValidationReport other) {
        violations.addAll(other.violations);
    }

    public boolean isOk() {
        return !hasErrors();
    }

    public boolean hasErrors() {
        return violations.stream().anyMatch(v -> v.level() == ConstraintLevel.ERROR);
    }

    public boolean hasWarnings() {
        return violations.stream().anyMatch(v -> v.level() == ConstraintLevel.WARNING);
    }

    public List<ConstraintViolation> getViolations() {
        return Collections.unmodifiableList(violations);
    }

    public List<ConstraintViolation> getErrors() {
        return violations.stream().filter(v -> v.level() == ConstraintLevel.ERROR).toList();
    }

    public List<ConstraintViolation> getWarnings() {
        return violations.stream().filter(v -> v.level() == ConstraintLevel.WARNING).toList();
    }

    @Override
    public String toString() {
        if (violations.isEmpty()) {
            return "ValidationReport(OK)";
        }
        StringBuilder sb = new StringBuilder("ValidationReport(\n");
        for (ConstraintViolation v : violations) {
            sb.append("  [").append(v.level()).append("] ").append(v.rule())
                    .append(": ").append(v.message()).append('\n');
        }
        return sb.append(")").toString();
    }
}
