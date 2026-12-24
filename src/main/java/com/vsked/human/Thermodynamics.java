package com.vsked.human;

import java.util.Map;
import java.util.Objects;

/**
 * DNA 热力学参数计算（SantaLucia 1998 最近邻模型）。
 * ΔH 单位 kcal/mol，ΔS 单位 cal/(mol·K)，温度单位 ℃，Tm 单位 ℃。
 */
public final class Thermodynamics {
    private static final double R = 1.987;
    private static final double KELVIN = 273.15;
    private static final double HAIRPIN_LOOP_INIT = 3.4;

    private record NN(double dH, double dS) {
    }

    /** SantaLucia (1998) 统一最近邻参数 */
    private static final Map<String, NN> NN_TABLE = Map.ofEntries(
            Map.entry("AA", new NN(-7.9, -22.2)), Map.entry("TT", new NN(-7.9, -22.2)),
            Map.entry("AT", new NN(-7.2, -20.4)),
            Map.entry("TA", new NN(-7.2, -21.3)),
            Map.entry("CA", new NN(-8.5, -22.7)), Map.entry("TG", new NN(-8.5, -22.7)),
            Map.entry("GT", new NN(-8.4, -22.4)), Map.entry("AC", new NN(-8.4, -22.4)),
            Map.entry("CT", new NN(-7.8, -21.0)), Map.entry("AG", new NN(-7.8, -21.0)),
            Map.entry("GA", new NN(-8.2, -22.2)), Map.entry("TC", new NN(-8.2, -22.2)),
            Map.entry("CG", new NN(-10.6, -27.2)),
            Map.entry("GC", new NN(-9.8, -24.4)),
            Map.entry("GG", new NN(-8.0, -19.9)), Map.entry("CC", new NN(-8.0, -19.9))
    );

    private Thermodynamics() {
    }

    /** GC 含量（0~1） */
    public static double gcContent(DnaSequence seq) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (seq.isEmpty()) return 0;
        int gc = 0;
        for (int i = 0; i < seq.length(); i++) {
            if (seq.getBase(i).isGc()) gc++;
        }
        return (double) gc / seq.length();
    }

    /** Wallace 规则，适用于短寡核苷酸（长度小于 14bp） */
    public static double meltingTemperatureWallace(DnaSequence seq) {
        Objects.requireNonNull(seq, "序列不能为 null");
        int at = 0, gc = 0;
        for (int i = 0; i < seq.length(); i++) {
            if (seq.getBase(i).isGc()) gc++; else at++;
        }
        return 2.0 * at + 4.0 * gc;
    }

    /** 计算最近邻焓变/熵变，返回 {dH, dS} */
    public static double[] nearestNeighbor(DnaSequence seq) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (seq.length() < 2) return new double[]{0, 0};
        double dH = 0, dS = 0;
        for (char end : new char[]{seq.getBase(0).name().charAt(0),
                seq.getBase(seq.length() - 1).name().charAt(0)}) {
            if (end == 'G' || end == 'C') {
                dH += 0.1;
                dS += -2.8;
            } else {
                dH += 2.3;
                dS += 4.1;
            }
        }
        for (int i = 0; i < seq.length() - 1; i++) {
            String pair = seq.getBase(i).name() + seq.getBase(i + 1).name();
            NN nn = NN_TABLE.get(pair);
            dH += nn.dH();
            dS += nn.dS();
        }
        if (isSelfComplementary(seq)) {
            dS -= 1.4;
        }
        return new double[]{dH, dS};
    }

    /** 盐浓度与链浓度校正后的熔解温度 Tm（℃） */
    public static double meltingTemperature(DnaSequence seq, double naM, double strandNm) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (seq.length() < 2) return 0;
        if (naM <= 0 || strandNm <= 0) {
            throw new IllegalArgumentException("钠离子浓度与链浓度必须为正数");
        }
        double[] nn = nearestNeighbor(seq);
        double dH = nn[0] * 1000.0;
        // SantaLucia 盐校正使用摩尔浓度（[Na+] M）
        double dS = nn[1] + 0.368 * (seq.length() - 1) * Math.log(naM / 1000.0);
        double ct = strandNm * 1e-9;
        double denominator = dS + R * Math.log(isSelfComplementary(seq) ? ct : ct / 4.0);
        if (denominator >= 0) return Double.POSITIVE_INFINITY;
        return dH / denominator - KELVIN;
    }

    /** 吉布斯自由能 ΔG（kcal/mol），默认 37℃ */
    public static double gibbsFreeEnergy(double dH, double dS, double tempC) {
        return dH - (tempC + KELVIN) * dS / 1000.0;
    }

    /** 是否自互补（回文双链） */
    public static boolean isSelfComplementary(DnaSequence seq) {
        return seq.equals(seq.reverseComplement());
    }

    /**
     * 估算最稳定发夹结构的 ΔG（kcal/mol）：
     * 扫描所有长度 >= minStem 的反向互补双臂，茎用最近邻模型，环加启动惩罚。
     * 无符合条件的发夹返回 0。
     */
    public static double hairpinFreeEnergy(DnaSequence seq, int minStem) {
        Objects.requireNonNull(seq, "序列不能为 null");
        if (minStem < 1 || seq.length() < 2 * minStem + 1) return 0;
        double best = 0;
        for (int stem = minStem; stem <= 20 && stem * 2 + 3 <= seq.length(); stem++) {
            for (int loop = 1; loop <= 8 && stem * 2 + loop <= seq.length(); loop++) {
                for (int left = 0; left + 2 * stem + loop <= seq.length(); left++) {
                    int right = left + 2 * stem + loop;
                    DnaSequence arm = seq.subSequence(left, left + stem);
                    DnaSequence otherArm = seq.subSequence(right - stem, right);
                    if (!arm.reverseComplement().equals(otherArm)) continue;
                    double[] nn = nearestNeighbor(arm);
                    double stemDG = gibbsFreeEnergy(nn[0], nn[1], 37.0);
                    double loopDG = HAIRPIN_LOOP_INIT + 0.4 * loop;
                    best = Math.min(best, stemDG + loopDG);
                }
            }
        }
        return best;
    }
}
