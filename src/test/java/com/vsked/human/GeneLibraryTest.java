package com.vsked.human;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class GeneLibraryTest {

    @Test
    public void testBuiltins() {
        GeneLibrary lib = new GeneLibrary();
        assertEquals(lib.get("T7_PROMOTER").toString(), "TAATACGACTCACTATAGGG");
        assertEquals(lib.get("EGFP_CDS").length(), 720);
        assertEquals(lib.get("EGFP_CDS").toString().substring(0, 6), "ATGGTG");
        assertEquals(lib.get("EGFP_CDS").toString().substring(717), "TAA");
        assertEquals(lib.get("EGFP_NTERM").length(), 54);
        assertTrue(lib.has("RBS_SD"));
        assertTrue(lib.description("T7_PROMOTER").contains("启动子"));
        assertThrows(CompileException.class, () -> lib.get("NO_SUCH_GENE"));
    }

    @Test
    public void testLoadFasta() throws Exception {
        String fasta = ">my_gene sample gene\nacgtacgt\nGGGGTTTT\n>second\nAAA\n";
        GeneLibrary lib = new GeneLibrary();
        Map<String, DnaSequence> loaded = lib.loadFasta(fasta);
        assertEquals(loaded.size(), 2);
        assertEquals(loaded.get("my_gene").toString(), "ACGTACGTGGGGTTTT");
        assertEquals(loaded.get("second").toString(), "AAA");
        assertEquals(lib.get("my_gene"), loaded.get("my_gene"));

        Map<String, DnaSequence> fromStream = new GeneLibrary().loadFasta(
                new ByteArrayInputStream(fasta.getBytes(StandardCharsets.UTF_8)));
        assertEquals(fromStream.get("my_gene"), loaded.get("my_gene"));
    }
}
