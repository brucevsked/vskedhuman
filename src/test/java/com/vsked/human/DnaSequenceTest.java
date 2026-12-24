package com.vsked.human;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Random;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotSame;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class DnaSequenceTest {

    @DataProvider(name = "lengths")
    public Object[][] lengths() {
        return new Object[][]{{0}, {1}, {2}, {3}, {4}, {31}, {32}, {33}, {63}, {64}, {65}, {96}, {97}, {128}, {129}};
    }

    private static String randomSeq(Random r, int n) {
        char[] bases = "ACGT".toCharArray();
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(bases[r.nextInt(4)]);
        }
        return sb.toString();
    }

    private static String complementOf(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = s.length() - 1; i >= 0; i--) {
            sb.append(Base.fromChar(s.charAt(i)).complement().name());
        }
        return sb.toString();
    }

    @Test
    public void testBaseEncodingAndComplement() {
        assertEquals(Base.A.getBits(), 0b00);
        assertEquals(Base.C.getBits(), 0b01);
        assertEquals(Base.G.getBits(), 0b10);
        assertEquals(Base.T.getBits(), 0b11);
        assertEquals(Base.A.complement(), Base.T);
        assertEquals(Base.T.complement(), Base.A);
        assertEquals(Base.C.complement(), Base.G);
        assertEquals(Base.G.complement(), Base.C);
        assertEquals(Base.fromChar('a'), Base.A);
        assertEquals(Base.fromBits(2), Base.G);
        assertThrows(IllegalArgumentException.class, () -> Base.fromBits(4));
        assertThrows(IllegalArgumentException.class, () -> Base.fromChar('N'));
    }

    @Test
    public void testPackingLayout() {
        DnaSequence seq = new DnaSequence("ACGT");
        assertEquals(seq.wordCount(), 1);
        assertEquals(seq.getWord(0), 0xE4L);
        assertEquals(seq.toBytes(), new byte[]{(byte) 0xE4});

        String s36 = "ACGT".repeat(9);
        DnaSequence d = new DnaSequence(s36);
        assertEquals(d.wordCount(), 2);
        assertEquals(d.getWord(0), 0xE4E4E4E4E4E4E4E4L);
        assertEquals(d.getWord(1), 0xE4L);
        assertEquals(d.toBytes().length, 9);
    }

    @Test(dataProvider = "lengths")
    public void testPackingAndComplementRoundTrip(int n) {
        DnaSequence d = new DnaSequence(randomSeq(new Random(n + 1L), n));
        assertEquals(d.length(), n);
        assertEquals(d.wordCount(), (n + 31) / 32);
        assertEquals(d.toString(), new DnaSequence(d.toString()).toString());
        assertEquals(d.complement().toString(),
                new StringBuilder(d.toString()).toString().replace("A", "#").replace("T", "A")
                        .replace("#", "T").replace("C", "#").replace("G", "C").replace("#", "G"));
        assertEquals(d.reverseComplement().toString(), complementOf(d.toString()));
        assertEquals(d.reverseComplement().reverseComplement(), d);
        assertEquals(DnaSequence.fromWords(d.toWords(), n), d);
        assertEquals(DnaSequence.fromBytes(d.toBytes(), n), d);
        assertEquals(DnaSequence.fromWords(d.toWords(), n).hashCode(), d.hashCode());
        assertEquals(d.concat(DnaSequence.empty()), d);
        assertEquals(DnaSequence.empty().concat(d), d);
        if (n > 0) {
            assertEquals(d.subSequence(0, n), d);
            assertTrue(d.matches(d, 0, 0, n));
        }
        for (int cut = 0; cut <= n; cut += Math.max(1, n / 5)) {
            assertEquals(d.subSequence(0, cut).concat(d.subSequence(cut, n)), d);
        }
    }

    @Test
    public void testImmutability() {
        DnaSequence original = new DnaSequence("ACGTACGT");
        DnaSequence modified = original.withBase(0, Base.T);
        assertEquals(original.toString(), "ACGTACGT");
        assertEquals(modified.toString(), "TCGTACGT");
        assertNotSame(original, modified);

        DnaSequence wordModified = original.withWord(0, 0b11L);
        assertEquals(original.getWord(0), 0xE4E4L);
        assertEquals(wordModified.getBase(0), Base.T);
        assertEquals(wordModified.getBase(1), Base.A);

        long[] exported = original.toWords();
        exported[0] = 0;
        assertEquals(original.getWord(0), 0xE4E4L);

        byte[] bytes = original.toBytes();
        bytes[0] = 0;
        assertEquals(original.getBase(0), Base.A);

        long[] source = {0xE4L};
        DnaSequence fromWords = DnaSequence.fromWords(source, 4);
        source[0] = 0;
        assertEquals(fromWords.toString(), "ACGT");

        byte[] byteSource = {(byte) 0xE4};
        DnaSequence fromBytes = DnaSequence.fromBytes(byteSource, 4);
        byteSource[0] = 0;
        assertEquals(fromBytes.toString(), "ACGT");
    }

    @Test
    public void testStreamSerialization() throws IOException {
        DnaSequence d = new DnaSequence("ACGTACGTACGTACGTACGTACGTACGTACGTACGT");
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        d.writeTo(new DataOutputStream(baos));
        DnaSequence restored = DnaSequence.readFrom(
                new DataInputStream(new ByteArrayInputStream(baos.toByteArray())));
        assertEquals(restored, d);
        assertEquals(DnaSequence.empty().toString(), "");
    }

    @Test
    public void testBoundsAndInvalidInput() {
        DnaSequence d = new DnaSequence("ACGT");
        assertThrows(IndexOutOfBoundsException.class, () -> d.getBase(4));
        assertThrows(IndexOutOfBoundsException.class, () -> d.getBase(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> d.withBase(4, Base.A));
        assertThrows(IndexOutOfBoundsException.class, () -> d.getWord(1));
        assertThrows(IndexOutOfBoundsException.class, () -> d.subSequence(0, 5));
        assertThrows(IndexOutOfBoundsException.class, () -> d.matches(d, 0, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> DnaSequence.fromWords(new long[1], 33));
        assertThrows(IllegalArgumentException.class, () -> DnaSequence.fromBytes(new byte[1], 5));
        assertThrows(IllegalArgumentException.class, () -> new DnaSequence("ACGN"));
        assertThrows(NullPointerException.class, () -> new DnaSequence(null));
    }
}
