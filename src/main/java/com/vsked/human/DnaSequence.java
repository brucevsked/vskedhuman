package com.vsked.human;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;

/**
 * 不可变的4进制DNA序列：2比特/碱基，按小端序打包进 long[]
 * 每个 long 存 32 个碱基（64位 / 2位），低位在前。
 * 任何"修改"操作均返回新实例，因此可安全共享（如 BioWord 的元件序列）。
 */
public class DnaSequence {
    private static final int BASES_PER_LONG = 32;
    private static final int BASES_PER_BYTE = 4;
    private static final long BASE_MASK = 0b11L;
    private static final long FULL_MASK = -1L;

    private final long[] words;
    private final int length;

    /** 从 A/C/G/T 字符串读取并打包（大小写不敏感） */
    public DnaSequence(String seq) {
        Objects.requireNonNull(seq, "序列不能为 null");
        this.length = seq.length();
        this.words = new long[wordCount(length)];
        for (int i = 0; i < length; i++) {
            writeBase(words, i, Base.fromChar(seq.charAt(i)));
        }
    }

    private DnaSequence(long[] words, int length, boolean trusted) {
        this.length = length;
        this.words = trusted ? words : Arrays.copyOf(words, wordCount(length));
        clearTrailingBits();
    }

    /** 空序列 */
    public static DnaSequence empty() {
        return new DnaSequence("");
    }

    /** 从打包字读取序列，用于内存/磁盘反序列化 */
    public static DnaSequence fromWords(long[] words, int length) {
        Objects.requireNonNull(words, "打包字数组不能为 null");
        if (length < 0 || length > words.length * BASES_PER_LONG) {
            throw new IllegalArgumentException("序列长度超出打包字容量: " + length);
        }
        return new DnaSequence(words, length, false);
    }

    /** 从紧凑字节（4碱基/字节）读取序列 */
    public static DnaSequence fromBytes(byte[] bytes, int length) {
        Objects.requireNonNull(bytes, "字节数组不能为 null");
        if (length < 0 || byteCount(length) > bytes.length) {
            throw new IllegalArgumentException("序列长度超出字节数组容量: " + length);
        }
        long[] words = new long[wordCount(length)];
        for (int i = 0; i < length; i++) {
            int shift = (i % BASES_PER_BYTE) * Base.BITS;
            int bits = (bytes[i / BASES_PER_BYTE] >>> shift) & Base.MASK;
            words[i / BASES_PER_LONG] |= (long) bits << ((i % BASES_PER_LONG) * Base.BITS);
        }
        return new DnaSequence(words, length, true);
    }

    /** 从数据流读取：int 长度 + 打包字 */
    public static DnaSequence readFrom(DataInput in) throws IOException {
        Objects.requireNonNull(in, "输入流不能为 null");
        int length = in.readInt();
        if (length < 0) {
            throw new IOException("非法序列长度: " + length);
        }
        long[] words = new long[wordCount(length)];
        for (int i = 0; i < words.length; i++) {
            words[i] = in.readLong();
        }
        return new DnaSequence(words, length, true);
    }

    /** 写出到数据流：int 长度 + 打包字 */
    public void writeTo(DataOutput out) throws IOException {
        Objects.requireNonNull(out, "输出流不能为 null");
        out.writeInt(length);
        for (long word : words) {
            out.writeLong(word);
        }
    }

    /** 导出打包字（防御性拷贝），每个 long 存 32 个碱基 */
    public long[] toWords() {
        return Arrays.copyOf(words, words.length);
    }

    /** 导出紧凑字节（4碱基/字节，防御性拷贝） */
    public byte[] toBytes() {
        byte[] bytes = new byte[byteCount(length)];
        for (int i = 0; i < length; i++) {
            int shift = (i % BASES_PER_LONG) * Base.BITS;
            int bits = (int) ((words[i / BASES_PER_LONG] >>> shift) & BASE_MASK);
            bytes[i / BASES_PER_BYTE] |= (byte) (bits << ((i % BASES_PER_BYTE) * Base.BITS));
        }
        return bytes;
    }

    /** 读取第 index 个碱基 —— O(1) 位运算 */
    public Base getBase(int index) {
        checkIndex(index);
        int wordIdx = index / BASES_PER_LONG;
        int offset = (index % BASES_PER_LONG) * Base.BITS;
        return Base.fromBits((int) ((words[wordIdx] >>> offset) & BASE_MASK));
    }

    /** 返回替换第 index 个碱基后的新序列，原序列不变 */
    public DnaSequence withBase(int index, Base base) {
        checkIndex(index);
        Objects.requireNonNull(base, "碱基不能为 null");
        long[] copy = Arrays.copyOf(words, words.length);
        writeBase(copy, index, base);
        return new DnaSequence(copy, length, true);
    }

    /** 读取第 wordIdx 个4进制打包字（32个碱基） */
    public long getWord(int wordIdx) {
        checkWordIndex(wordIdx);
        return words[wordIdx];
    }

    /** 返回替换第 wordIdx 个打包字后的新序列，末字无效高位自动清零 */
    public DnaSequence withWord(int wordIdx, long packed) {
        checkWordIndex(wordIdx);
        long[] copy = Arrays.copyOf(words, words.length);
        copy[wordIdx] = packed;
        return new DnaSequence(copy, length, true);
    }

    private static void writeBase(long[] target, int index, Base base) {
        int wordIdx = index / BASES_PER_LONG;
        int offset = (index % BASES_PER_LONG) * Base.BITS;
        target[wordIdx] = (target[wordIdx] & ~(BASE_MASK << offset))
                | ((long) base.getBits() << offset);
    }

    /** 同序互补链（不反向）：逐字按位取反 */
    public DnaSequence complement() {
        long[] comp = new long[words.length];
        for (int i = 0; i < words.length; i++) {
            comp[i] = words[i] ^ FULL_MASK;
        }
        return new DnaSequence(comp, length, true);
    }

    /** 反向互补链（双链DNA的核心操作）：位级打包生成 */
    public DnaSequence reverseComplement() {
        long[] rc = new long[words.length];
        for (int r = 0; r < length; r++) {
            Base b = getBase(length - 1 - r).complement();
            int offset = (r % BASES_PER_LONG) * Base.BITS;
            rc[r / BASES_PER_LONG] |= (long) b.getBits() << offset;
        }
        return new DnaSequence(rc, length, true);
    }

    /** 快速序列匹配（用于模拟杂交） */
    public boolean matches(DnaSequence other, int thisStart, int otherStart, int len) {
        Objects.requireNonNull(other, "目标序列不能为 null");
        if (len < 0 || thisStart < 0 || otherStart < 0
                || thisStart + len > length || otherStart + len > other.length) {
            throw new IndexOutOfBoundsException("匹配区间越界");
        }
        for (int i = 0; i < len; i++) {
            if (getBase(thisStart + i) != other.getBase(otherStart + i)) {
                return false;
            }
        }
        return true;
    }

    /** 目标子序列首次出现的位置，未找到返回 -1 */
    public int indexOf(DnaSequence target) {
        Objects.requireNonNull(target, "目标序列不能为 null");
        if (target.length > length) return -1;
        for (int i = 0; i + target.length <= length; i++) {
            if (matches(target, i, 0, target.length)) return i;
        }
        return -1;
    }

    /** 是否包含目标子序列 */
    public boolean contains(DnaSequence target) {
        return indexOf(target) >= 0;
    }

    /** 截取 [start, end) 子序列，位级拷贝 */
    public DnaSequence subSequence(int start, int end) {
        if (start < 0 || end < start || end > length) {
            throw new IndexOutOfBoundsException("子序列区间越界: [" + start + ", " + end + ")");
        }
        int len = end - start;
        long[] sub = new long[wordCount(len)];
        for (int i = 0; i < len; i++) {
            int src = start + i;
            long bits = getPackedBase(words, src);
            int dstOffset = (i % BASES_PER_LONG) * Base.BITS;
            sub[i / BASES_PER_LONG] |= bits << dstOffset;
        }
        return new DnaSequence(sub, len, true);
    }

    /** 拼接两条链，返回新序列 */
    public DnaSequence concat(DnaSequence other) {
        Objects.requireNonNull(other, "待拼接序列不能为 null");
        int total = length + other.length;
        long[] merged = new long[wordCount(total)];
        for (int i = 0; i < length; i++) {
            merged[i / BASES_PER_LONG] |= getPackedBase(words, i) << ((i % BASES_PER_LONG) * Base.BITS);
        }
        for (int i = 0; i < other.length; i++) {
            int dst = length + i;
            merged[dst / BASES_PER_LONG] |= getPackedBase(other.words, i) << ((dst % BASES_PER_LONG) * Base.BITS);
        }
        return new DnaSequence(merged, total, true);
    }

    public int length() {
        return length;
    }

    public boolean isEmpty() {
        return length == 0;
    }

    /** 占用的 long 字个数 */
    public int wordCount() {
        return words.length;
    }

    private static long getPackedBase(long[] src, int index) {
        int offset = (index % BASES_PER_LONG) * Base.BITS;
        return (src[index / BASES_PER_LONG] >>> offset) & BASE_MASK;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= length) {
            throw new IndexOutOfBoundsException("碱基下标越界: " + index + ", 长度: " + length);
        }
    }

    private void checkWordIndex(int wordIdx) {
        if (wordIdx < 0 || wordIdx >= words.length) {
            throw new IndexOutOfBoundsException("打包字下标越界: " + wordIdx);
        }
    }

    /** 末字中超出 length 的高位槽归零，保证打包形式唯一 */
    private void clearTrailingBits() {
        int validBases = length % BASES_PER_LONG;
        if (validBases != 0 && words.length > 0) {
            long mask = (1L << (validBases * Base.BITS)) - 1L;
            words[words.length - 1] &= mask;
        }
    }

    private static int wordCount(int length) {
        return (length + BASES_PER_LONG - 1) / BASES_PER_LONG;
    }

    private static int byteCount(int length) {
        return (length + BASES_PER_BYTE - 1) / BASES_PER_BYTE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DnaSequence other)) return false;
        return length == other.length && Arrays.equals(words, other.words);
    }

    @Override
    public int hashCode() {
        return 31 * length + Arrays.hashCode(words);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(getBase(i).name());
        }
        return sb.toString();
    }
}
