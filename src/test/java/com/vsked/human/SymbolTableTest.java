package com.vsked.human;

import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class SymbolTableTest {

    @Test
    public void testDefineResolveAndSnapshot() {
        SymbolTable table = new SymbolTable();
        DnaSequence seq = new DnaSequence("ACGT");
        table.defineConstant("GENE_A", seq);
        assertTrue(table.has("GENE_A"));
        assertEquals(table.size(), 1);
        assertEquals(table.resolve("GENE_A"), seq);
        assertThrows(CompileException.class, () -> table.defineConstant("GENE_A", seq));
        assertThrows(CompileException.class, () -> table.resolve("UNKNOWN"));
        assertThrows(CompileException.class, () -> table.define("1BAD", seq));
        assertThrows(NullPointerException.class, () -> table.define("OK", null));
        assertThrows(UnsupportedOperationException.class, () -> table.snapshot().put("X", seq));
    }

    @Test
    public void testRedefine() {
        SymbolTable table = new SymbolTable();
        table.define("X", new DnaSequence("AAAA"));
        table.define("X", new DnaSequence("TTTT"));
        assertEquals(table.resolve("X").toString(), "TTTT");
    }
}
