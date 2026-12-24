package com.vsked.human;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 基因/元件库：内置真实可核对的序列，并支持从 FASTA 加载完整基因。
 */
public class GeneLibrary {
    /** 标准 EGFP 编码区（720bp，含终止密码子 TAA，239 个氨基酸） */
    public static final String EGFP_CDS =
            "ATGGTGAGCAAGGGCGAGGAGCTGTTCACC" +
            "GGGGTGGTGCCCATCCTGGTCGAGCTGGAC" +
            "GGCGACGTAAACGGCCACAAGTTCAGCGTG" +
            "TCCGGCGAGGGCGAGGGCGATGCCACCTAC" +
            "GGCAAGCTGACCCTGAAGTTCATCTGCACC" +
            "ACCGGCAAGCTGCCCGTGCCCTGGCCCACC" +
            "CTCGTGACCACCCTGACCTACGGCGTGCAG" +
            "TGCTTCAGCCGCTACCCCGACCACATGAAG" +
            "CAGCACGACTTCTTCAAGTCCGCCATGCCC" +
            "GAAGGCTACGTCCAGGAGCGCACCATCTTC" +
            "TTCAAGGACGACGGCAACTACAAGACCCGC" +
            "GCCGAGGTGAAGTTCGAGGGCGACACCCTG" +
            "GTGAACCGCATCGAGCTGAAGGGCATCGAC" +
            "TTCAAGGAGGACGGCAACATCCTGGGGCAC" +
            "AAGCTGGAGTACAACTACAACAGCCACAAC" +
            "GTCTATATCATGGCCGACAAGCAGAAGAAC" +
            "GGCATCAAGGTGAACTTCAAGATCCGCCAC" +
            "AACATCGAGGACGGCAGCGTGCAGCTCGCC" +
            "GACCACTACCAGCAGAACACCCCCATCGGC" +
            "GACGGCCCCGTGCTGCTGCCCGACAACCAC" +
            "TACCTGAGCACCCAGTCCGCCCTGAGCAAA" +
            "GACCCCAACGAGAAGCGCGATCACATGGTC" +
            "CTGCTGGAGTTCGTGACCGCCGCCGGGATC" +
            "ACTCTCGGCATGGACGAGCTGTACAAGTAA";

    private final Map<String, DnaSequence> genes = new LinkedHashMap<>();
    private final Map<String, String> descriptions = new LinkedHashMap<>();

    public GeneLibrary() {
        registerBuiltins();
    }

    private void registerBuiltins() {
        add("T7_PROMOTER", "TAATACGACTCACTATAGGG", "T7 RNA 聚合酶启动子（20bp）");
        add("LAC_OPERATOR", "AATTGTGAGCGGATAACAATT", "lacO1 操纵基因（22bp）");
        add("RBS_SD", "AGGAGG", "Shine-Dalgarno 核糖体结合位点（6bp）");
        add("HIS_TAG", "CACCACCACCACCACCAC", "6×His 亲和标签（18bp）");
        add("EGFP_CDS", EGFP_CDS, "增强型绿色荧光蛋白完整编码区（720bp，含终止子）");
        add("EGFP_NTERM", EGFP_CDS.substring(0, 54), "EGFP 编码区 N 端片段（54bp）");
        // 合成强终止子发夹（示意，非天然序列）：12bp 茎 + 4bp 环
        add("TERMINATOR_HAIRPIN", "GCTAGCTAGGCTTTTTAGCCTAGCTAGC", "合成终止子发夹（示意）");
        // 逻辑门功能链（AND/OR/NOT），与 GateStrands 唯一同源
        addSequence("AND_GATE", GateStrands.andGate(), "AND 门门链");
        addSequence("AND_INPUT_A", GateStrands.andInputA(), "AND 门输入链 A");
        addSequence("AND_INPUT_B", GateStrands.andInputB(), "AND 门输入链 B");
        addSequence("AND_INTERMEDIATE", GateStrands.andIntermediate(), "AND 门中间链");
        addSequence("AND_OUTPUT", GateStrands.andOutput(), "AND 门输出链");
        addSequence("OR_GATE", GateStrands.orGate(), "OR 门门链");
        addSequence("OR_INPUT_A", GateStrands.orInputA(), "OR 门输入链 A");
        addSequence("OR_INPUT_B", GateStrands.orInputB(), "OR 门输入链 B");
        addSequence("OR_OUTPUT", GateStrands.orOutput(), "OR 门输出链");
        addSequence("NOT_GATE", GateStrands.notGate(), "NOT 门门链");
        addSequence("NOT_INPUT", GateStrands.notInput(), "NOT 门输入链");
        addSequence("NOT_OUTPUT", GateStrands.notOutput(), "NOT 门输出链");
    }

    private void addSequence(String name, DnaSequence sequence, String description) {
        genes.put(name, sequence);
        descriptions.put(name, description == null ? "" : description);
    }

    /** 注册或覆盖基因/元件 */
    public void add(String name, String sequence, String description) {
        Objects.requireNonNull(name, "名称不能为 null");
        genes.put(name, new DnaSequence(Objects.requireNonNull(sequence, "序列不能为 null")));
        descriptions.put(name, description == null ? "" : description);
    }

    public DnaSequence get(String name) {
        DnaSequence seq = genes.get(name);
        if (seq == null) {
            throw new CompileException("基因库中不存在: " + name);
        }
        return seq;
    }

    public String description(String name) {
        return descriptions.getOrDefault(name, "");
    }

    public boolean has(String name) {
        return genes.containsKey(name);
    }

    public Map<String, DnaSequence> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(genes));
    }

    /** 解析 FASTA 文本并注册其中所有序列（忽略非 ATCG 字符） */
    public Map<String, DnaSequence> loadFasta(String fasta) {
        Objects.requireNonNull(fasta, "FASTA 内容不能为 null");
        Map<String, DnaSequence> loaded = new LinkedHashMap<>();
        String name = null;
        StringBuilder seq = new StringBuilder();
        for (String line : fasta.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.startsWith(">")) {
                if (name != null && seq.length() > 0) {
                    loaded.put(name, new DnaSequence(seq.toString()));
                    add(name, seq.toString(), "FASTA 导入");
                }
                String header = trimmed.substring(1).trim();
                int space = header.indexOf(' ');
                name = space < 0 ? header : header.substring(0, space);
                seq.setLength(0);
            } else if (name != null) {
                for (char c : trimmed.toCharArray()) {
                    char u = Character.toUpperCase(c);
                    if (u == 'A' || u == 'C' || u == 'G' || u == 'T') {
                        seq.append(u);
                    }
                }
            }
        }
        if (name != null && seq.length() > 0) {
            loaded.put(name, new DnaSequence(seq.toString()));
            add(name, seq.toString(), "FASTA 导入");
        }
        return loaded;
    }

    public Map<String, DnaSequence> loadFasta(InputStream in) throws IOException {
        Objects.requireNonNull(in, "输入流不能为 null");
        return loadFasta(new String(in.readAllBytes(), StandardCharsets.UTF_8));
    }
}
