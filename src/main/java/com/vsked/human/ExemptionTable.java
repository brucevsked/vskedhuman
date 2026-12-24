package com.vsked.human;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 元件级约束豁免表：按元件名豁免特定规则。
 * <p>例如终止子本身就是功能发夹，应豁免"发夹结构"检查；逻辑门链同样豁免发夹与熔解温度。
 */
public class ExemptionTable {
    private final Map<String, Set<String>> exact = new HashMap<>();
    private final Map<String, Set<String>> prefixes = new HashMap<>();

    public ExemptionTable() {
    }

    /** 默认豁免表：终止子与逻辑门链豁免发夹，逻辑门链豁免熔解温度 */
    public static ExemptionTable defaultTable() {
        ExemptionTable table = new ExemptionTable();
        table.exempt("TERMINATOR_HAIRPIN", "发夹结构");
        table.exemptPrefix("AND_", "发夹结构", "熔解温度");
        table.exemptPrefix("OR_", "发夹结构", "熔解温度");
        table.exemptPrefix("NOT_", "发夹结构", "熔解温度");
        return table;
    }

    public void exempt(String element, String... rules) {
        exact.computeIfAbsent(element, k -> new HashSet<>()).addAll(Set.of(rules));
    }

    public void exemptPrefix(String prefix, String... rules) {
        prefixes.computeIfAbsent(prefix, k -> new HashSet<>()).addAll(Set.of(rules));
    }

    public boolean isExempt(String element, String rule) {
        if (element == null) {
            return false;
        }
        Set<String> rules = exact.get(element);
        if (rules != null && rules.contains(rule)) {
            return true;
        }
        for (var entry : prefixes.entrySet()) {
            if (element.startsWith(entry.getKey()) && entry.getValue().contains(rule)) {
                return true;
            }
        }
        return false;
    }
}
