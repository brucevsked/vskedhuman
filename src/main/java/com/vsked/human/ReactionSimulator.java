package com.vsked.human;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

public class ReactionSimulator {

    /**
     * 模拟两条链的杂交：找最长互补匹配区
     */
    public int simulateHybridization(DnaSequence strand1, DnaSequence strand2) {
        DnaSequence rc2 = strand2.reverseComplement();
        int maxMatch = 0;
        // 简单滑动窗口匹配（实际可优化为位并行算法）
        for (int i = 0; i < strand1.length(); i++) {
            for (int j = 0; j < rc2.length(); j++) {
                int match = 0;
                while (i + match < strand1.length()
                        && j + match < rc2.length()
                        && strand1.getBase(i + match) == rc2.getBase(j + match)) {
                    match++;
                }
                if (match > maxMatch) {
                    maxMatch = match;
                }
            }
        }
        return maxMatch; // 匹配长度越长，结合越稳定
    }

    public static void main(String[] args) throws IOException {
        // 核心数据层演示：4进制打包、互补、序列读写
        DnaSequence seq = new DnaSequence("ACGTACGTACGTACGTACGTACGTACGTACGTACGT");
        System.out.println("原始序列: " + seq);
        System.out.println("同序互补: " + seq.complement());
        System.out.println("反向互补: " + seq.reverseComplement());
        System.out.println("双链回环一致: " + seq.reverseComplement().reverseComplement().equals(seq));

        long[] words = seq.toWords();
        System.out.println("打包字数量: " + words.length + ", word[0]=0x" + Long.toHexString(words[0]));
        System.out.println("从打包字还原: " + DnaSequence.fromWords(words, seq.length()).equals(seq));
        byte[] bytes = seq.toBytes();
        System.out.println("紧凑字节长度: " + bytes.length + ", 还原: " + DnaSequence.fromBytes(bytes, seq.length()).equals(seq));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        seq.writeTo(new DataOutputStream(baos));
        DnaSequence fromStream = DnaSequence.readFrom(
                new DataInputStream(new ByteArrayInputStream(baos.toByteArray())));
        System.out.println("从数据流还原: " + fromStream.equals(seq));

        // 完整流程演示：指令 → DNA序列 → 杂交模拟
        DnaCompiler compiler = new DnaCompiler();
        List<BioInstruction> program = List.of(
                new BioInstruction("TRANSCRIBE(GFP_SEQUENCE)")
        );
        DnaSequence output = compiler.compile(program);
        System.out.println("编译产物序列: " + output);
        System.out.println("与互补链最长杂交: "
                + new ReactionSimulator().simulateHybridization(output, output.reverseComplement()));
    }
}
