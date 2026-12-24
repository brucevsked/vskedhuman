package com.vsked.human;

/**
 * 分级约束策略：每项约束可独立配置阈值与违规级别。
 * 不可变对象，withXxx 返回新策略。
 * 同聚物区分"软阈值"（默认 WARNING）与"硬阈值"（ERROR），以兼容真实基因序列。
 */
public class ConstraintPolicy {
    private final double minGc;
    private final double maxGc;
    private final int maxHomopolymer;
    private final int hardHomopolymer;
    private final int minHairpinStem;
    private final double maxHairpinDG;
    private final double minTmC;
    private final double maxTmC;
    private final double naM;
    private final double strandNm;
    private final ConstraintLevel gcLevel;
    private final ConstraintLevel homopolymerLevel;
    private final ConstraintLevel hairpinLevel;
    private final ConstraintLevel tmLevel;

    private ConstraintPolicy(double minGc, double maxGc, int maxHomopolymer, int hardHomopolymer,
                             int minHairpinStem, double maxHairpinDG, double minTmC, double maxTmC,
                             double naM, double strandNm,
                             ConstraintLevel gcLevel, ConstraintLevel homopolymerLevel,
                             ConstraintLevel hairpinLevel, ConstraintLevel tmLevel) {
        this.minGc = minGc;
        this.maxGc = maxGc;
        this.maxHomopolymer = maxHomopolymer;
        this.hardHomopolymer = hardHomopolymer;
        this.minHairpinStem = minHairpinStem;
        this.maxHairpinDG = maxHairpinDG;
        this.minTmC = minTmC;
        this.maxTmC = maxTmC;
        this.naM = naM;
        this.strandNm = strandNm;
        this.gcLevel = gcLevel;
        this.homopolymerLevel = homopolymerLevel;
        this.hairpinLevel = hairpinLevel;
        this.tmLevel = tmLevel;
    }

    /** 默认策略：仅极端同聚物（>8）为硬错误，其余为警告，不阻断真实基因 */
    public static ConstraintPolicy defaultPolicy() {
        return new ConstraintPolicy(0.40, 0.60, 4, 8, 6, -3.0, 35.0, 95.0,
                50.0, 250.0, ConstraintLevel.WARNING, ConstraintLevel.WARNING,
                ConstraintLevel.WARNING, ConstraintLevel.WARNING);
    }

    /** 严格策略：所有约束均为错误 */
    public static ConstraintPolicy strict() {
        return new ConstraintPolicy(0.40, 0.60, 4, 4, 6, -3.0, 35.0, 95.0,
                50.0, 250.0, ConstraintLevel.ERROR, ConstraintLevel.ERROR,
                ConstraintLevel.ERROR, ConstraintLevel.ERROR);
    }

    /** 宽松策略：全部仅提示 */
    public static ConstraintPolicy relaxed() {
        return new ConstraintPolicy(0.30, 0.70, 6, 12, 6, -6.0, 30.0, 100.0,
                50.0, 250.0, ConstraintLevel.INFO, ConstraintLevel.INFO,
                ConstraintLevel.INFO, ConstraintLevel.INFO);
    }

    public ConstraintPolicy withGcRange(double min, double max, ConstraintLevel level) {
        return new ConstraintPolicy(min, max, maxHomopolymer, hardHomopolymer, minHairpinStem,
                maxHairpinDG, minTmC, maxTmC, naM, strandNm, level, homopolymerLevel,
                hairpinLevel, tmLevel);
    }

    public ConstraintPolicy withHomopolymer(int maxRun, int hardRun, ConstraintLevel level) {
        return new ConstraintPolicy(minGc, maxGc, maxRun, hardRun, minHairpinStem,
                maxHairpinDG, minTmC, maxTmC, naM, strandNm, gcLevel, level,
                hairpinLevel, tmLevel);
    }

    public ConstraintPolicy withHairpin(int minStem, double maxDG, ConstraintLevel level) {
        return new ConstraintPolicy(minGc, maxGc, maxHomopolymer, hardHomopolymer, minStem,
                maxDG, minTmC, maxTmC, naM, strandNm, gcLevel, homopolymerLevel,
                level, tmLevel);
    }

    public ConstraintPolicy withTmRange(double min, double max, ConstraintLevel level) {
        return new ConstraintPolicy(minGc, maxGc, maxHomopolymer, hardHomopolymer, minHairpinStem,
                maxHairpinDG, min, max, naM, strandNm, gcLevel, homopolymerLevel,
                hairpinLevel, level);
    }

    public ConstraintPolicy withSalt(double naM, double strandNm) {
        return new ConstraintPolicy(minGc, maxGc, maxHomopolymer, hardHomopolymer, minHairpinStem,
                maxHairpinDG, minTmC, maxTmC, naM, strandNm, gcLevel, homopolymerLevel,
                hairpinLevel, tmLevel);
    }

    public double getMinGc() { return minGc; }
    public double getMaxGc() { return maxGc; }
    public int getMaxHomopolymer() { return maxHomopolymer; }
    public int getHardHomopolymer() { return hardHomopolymer; }
    public int getMinHairpinStem() { return minHairpinStem; }
    public double getMaxHairpinDG() { return maxHairpinDG; }
    public double getMinTmC() { return minTmC; }
    public double getMaxTmC() { return maxTmC; }
    public double getNaM() { return naM; }
    public double getStrandNm() { return strandNm; }
    public ConstraintLevel getGcLevel() { return gcLevel; }
    public ConstraintLevel getHomopolymerLevel() { return homopolymerLevel; }
    public ConstraintLevel getHairpinLevel() { return hairpinLevel; }
    public ConstraintLevel getTmLevel() { return tmLevel; }
}
