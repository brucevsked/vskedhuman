package com.vsked.human;

import java.util.List;
import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class DnaCompilerTest {

    @Test
    public void testTranscribeWithRealGene() {
        DnaCompiler compiler = new DnaCompiler();
        CompileResult result = compiler.compileWithReport(List.of(
                new BioInstruction("TRANSCRIBE(EGFP_CDS)")));
        DnaSequence expected = compiler.getGenes().get("T7_PROMOTER")
                .concat(compiler.getGenes().get("EGFP_CDS"))
                .concat(compiler.getGenes().get("TERMINATOR_HAIRPIN"));
        assertEquals(result.sequence(), expected);
        assertTrue(result.isOk());
    }

    @Test
    public void testSymbolTableInstructions() {
        DnaCompiler compiler = new DnaCompiler();
        compiler.compile(List.of(
                new BioInstruction("ASSIGN(MY_SEQ, ACGTACGT)"),
                new BioInstruction("COMPLEMENT(MY_COMP, MY_SEQ)"),
                new BioInstruction("REVERSE_COMPLEMENT(MY_RC, MY_SEQ)"),
                new BioInstruction("TRANSCRIBE(MY_SEQ)")));
        assertEquals(compiler.getSymbols().resolve("MY_SEQ").toString(), "ACGTACGT");
        assertEquals(compiler.getSymbols().resolve("MY_COMP").toString(), "TGCATGCA");
        assertEquals(compiler.getSymbols().resolve("MY_RC").toString(), "ACGTACGT");
        assertThrows(CompileException.class, () -> compiler.getSymbols().resolve("NOPE"));
    }

    @Test
    public void testFluorescentAndLogicGate() {
        DnaCompiler compiler = new DnaCompiler();
        CompileResult result = compiler.compileWithReport(List.of(
                new BioInstruction("OUTPUT_FLUORESCENT(EGFP_NTERM)"),
                new BioInstruction("LOGIC_AND(EGFP_NTERM, EGFP_NTERM)")));
        assertTrue(result.sequence().length() > 100);
        assertNotNull(compiler.getLastAndGate());
        assertTrue(result.report().isOk());
    }

    @Test
    public void testGradedConstraintEnforcement() {
        // 默认策略：同聚物 ERROR 阻断，GC 仅警告
        DnaCompiler compiler = new DnaCompiler();
        assertThrows(CompileException.class, () -> compiler.compile(List.of(
                new BioInstruction("TRANSCRIBE(AAAAAAAAAA)"))));
        assertTrue(compiler.getLastReport().hasErrors());

        // 宽松策略：同样的输入可通过
        DnaCompiler relaxed = new DnaCompiler(ConstraintPolicy.relaxed());
        CompileResult ok = relaxed.compileWithReport(List.of(
                new BioInstruction("TRANSCRIBE(AAAAAAAAAA)")));
        assertTrue(ok.isOk());
        assertFalse(ok.report().getViolations().isEmpty());

        // 严格策略：GC 异常升级为错误
        DnaCompiler strict = new DnaCompiler(ConstraintPolicy.strict());
        assertThrows(CompileException.class, () -> strict.compile(List.of(
                new BioInstruction("TRANSCRIBE(ATATATATATATATATATAT)"))));
    }

    @Test
    public void testInstructionErrors() {
        DnaCompiler compiler = new DnaCompiler();
        assertThrows(CompileException.class, () -> new BioInstruction("BAD"));
        assertThrows(CompileException.class, () -> new BioInstruction("TRANSCRIBE"));
        assertThrows(CompileException.class, () -> compiler.compile(List.of(
                new BioInstruction("UNKNOWN_OP(ACGT)"))));
        assertThrows(CompileException.class, () -> compiler.compile(List.of(
                new BioInstruction("TRANSCRIBE(ACGT, TTTT)"))));
    }
}
