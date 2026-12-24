package com.vsked.human;

import java.util.List;
import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class LogicGateCircuitTest {

    @Test
    public void testOrGateTruthTable() {
        OrGateReaction gate = OrGateReaction.standard();
        double gateNm = 10.0, in = 20.0;
        assertFalse(gate.evaluate(0, 0, gateNm, 60));
        assertTrue(gate.evaluate(in, 0, gateNm, 60));
        assertTrue(gate.evaluate(0, in, gateNm, 60));
        assertTrue(gate.evaluate(in, in, gateNm, 60));
        assertEquals(gate.outputAt(0, 0, gateNm, 60), 0.0, 1e-9);
        assertTrue(gate.outputAt(in, 0, gateNm, 60) > 5.0);
    }

    @Test
    public void testNotGateTruthTable() {
        NotGateReaction gate = NotGateReaction.standard();
        double gateNm = 10.0, in = 20.0;
        assertTrue(gate.evaluate(0, 0, gateNm, 60));
        assertFalse(gate.evaluate(in, 0, gateNm, 60));
        assertEquals(gate.outputAt(0, 0, gateNm, 60), gateNm, 1e-9);
        assertTrue(gate.outputAt(in, 0, gateNm, 60) < gateNm * 0.5);
    }

    @Test
    public void testGateStrandsInGeneLibrary() {
        GeneLibrary lib = new GeneLibrary();
        for (String name : List.of("AND_GATE", "AND_INPUT_A", "AND_INPUT_B", "AND_INTERMEDIATE",
                "AND_OUTPUT", "OR_GATE", "OR_INPUT_A", "OR_INPUT_B", "OR_OUTPUT",
                "NOT_GATE", "NOT_INPUT", "NOT_OUTPUT")) {
            assertTrue(lib.has(name), "缺少元件 " + name);
            assertFalse(lib.get(name).isEmpty());
        }
        assertEquals(AndGateReaction.fromLibrary(lib).gate(), GateStrands.andGate());
        assertEquals(OrGateReaction.fromLibrary(lib).gate(), GateStrands.orGate());
        assertEquals(NotGateReaction.fromLibrary(lib).gate(), GateStrands.notGate());
    }

    @Test
    public void testCompileGateAndSimulateFromCompiledDna() {
        DnaCompiler compiler = new DnaCompiler();
        CompileResult result = compiler.compileWithReport(List.of(
                new BioInstruction("LOGIC_AND(EGFP_NTERM, EGFP_NTERM)")));
        DnaSequence dna = result.sequence();
        assertTrue(result.isOk());
        assertNotNull(compiler.getLastAndGate());
        assertEquals(compiler.getLastLogicGate().type(), "AND");

        ReactionSimulator sim = new ReactionSimulator();
        assertEquals(sim.simulateCompiledGate(dna, "AND", 0, 20, 10, 60), 0.0, 1e-9);
        assertTrue(sim.simulateCompiledGate(dna, "AND", 20, 0, 10, 60) < 1e-6);
        assertTrue(sim.simulateCompiledGate(dna, "AND", 20, 20, 10, 60) > 5.0);
    }

    @Test
    public void testOrAndNotCompiledGates() {
        DnaCompiler compiler = new DnaCompiler();
        DnaSequence orDna = compiler.compile(List.of(
                new BioInstruction("LOGIC_OR(EGFP_NTERM, EGFP_NTERM)")));
        assertEquals(compiler.getLastLogicGate().type(), "OR");
        ReactionSimulator sim = new ReactionSimulator();
        assertEquals(sim.simulateCompiledGate(orDna, "OR", 0, 0, 10, 60), 0.0, 1e-9);
        assertTrue(sim.simulateCompiledGate(orDna, "OR", 20, 0, 10, 60) > 5.0);
        assertTrue(sim.simulateCompiledGate(orDna, "OR", 0, 20, 10, 60) > 5.0);

        DnaSequence notDna = compiler.compile(List.of(
                new BioInstruction("LOGIC_NOT(EGFP_NTERM)")));
        assertEquals(compiler.getLastLogicGate().type(), "NOT");
        assertTrue(sim.simulateCompiledGate(notDna, "NOT", 0, 0, 10, 60) > 5.0);
        assertTrue(sim.simulateCompiledGate(notDna, "NOT", 20, 0, 10, 60) < 5.0);
        assertThrows(CompileException.class, () -> sim.simulateCompiledGate(
                new DnaSequence("AAAA"), "AND", 20, 20, 10, 60));
    }

    @Test
    public void testConditionalExecutionCircuit() {
        DnaCompiler compiler = new DnaCompiler();
        DnaSequence off = compiler.compile(List.of(
                new BioInstruction("SET_SIGNAL(OUT, OFF)"),
                new BioInstruction("IF(OUT, EGFP_NTERM)")));
        assertEquals(off, DnaSequence.empty());

        DnaCompiler on = new DnaCompiler();
        DnaSequence result = on.compile(List.of(
                new BioInstruction("LOGIC_AND(EGFP_NTERM, EGFP_NTERM)"),
                new BioInstruction("EVAL_SIGNAL(GENE_ON, 10, 20, 20, 60)"),
                new BioInstruction("IF(GENE_ON, EGFP_NTERM)")));
        assertTrue(on.getSymbols().isSignalOn("GENE_ON"));
        DnaSequence expected = new DnaCompiler().getGenes().get("T7_PROMOTER")
                .concat(new DnaCompiler().getGenes().get("EGFP_NTERM"))
                .concat(new DnaCompiler().getGenes().get("TERMINATOR_HAIRPIN"));
        assertTrue(result.toString().endsWith(expected.toString()));
    }

    @Test
    public void testExemptionAndBoundaryCheck() {
        ExemptionTable exemptions = ExemptionTable.defaultTable();
        assertTrue(exemptions.isExempt("TERMINATOR_HAIRPIN", "发夹结构"));
        assertFalse(exemptions.isExempt("TERMINATOR_HAIRPIN", "同聚物"));
        assertTrue(exemptions.isExempt("AND_GATE", "发夹结构"));
        assertFalse(exemptions.isExempt("EGFP_CDS", "发夹结构"));

        GrammarRules rules = new GrammarRules();
        DnaSequence terminator = new GeneLibrary().get("TERMINATOR_HAIRPIN");
        ValidationReport exempted = rules.validate(terminator, ConstraintPolicy.defaultPolicy(),
                exemptions, "TERMINATOR_HAIRPIN");
        assertTrue(exempted.getViolations().stream().noneMatch(v -> v.rule().equals("发夹结构")));
        ValidationReport notExempted = rules.validate(terminator, ConstraintPolicy.defaultPolicy(),
                new ExemptionTable(), "TERMINATOR_HAIRPIN");
        assertTrue(notExempted.getViolations().stream().anyMatch(v -> v.rule().equals("发夹结构")));

        // 跨片段边界：左片段末尾 5 个 A + 右片段开头 5 个 A 形成 10 连 A
        ValidationReport boundary = rules.checkBoundary(
                new DnaSequence("ACGTAAAAA"), new DnaSequence("AAAAACGTA"),
                ConstraintPolicy.defaultPolicy(), "LEFT", "RIGHT");
        assertTrue(boundary.hasErrors());
        assertTrue(boundary.getErrors().stream().anyMatch(v -> v.rule().equals("边界同聚物")));

        ValidationReport cleanBoundary = rules.checkBoundary(
                new DnaSequence("ACGT"), new DnaSequence("TGCA"),
                ConstraintPolicy.defaultPolicy(), "LEFT", "RIGHT");
        assertTrue(cleanBoundary.getViolations().isEmpty());
    }
}
