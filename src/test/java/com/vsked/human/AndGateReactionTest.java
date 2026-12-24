package com.vsked.human;

import java.util.List;
import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class AndGateReactionTest {

    @Test
    public void testStandardStructure() {
        AndGateReaction gate = AndGateReaction.standard();
        assertTrue(gate.inputA().contains(new DnaSequence(AndGateReaction.DOMAIN_A)));
        assertTrue(gate.gate().contains(new DnaSequence(AndGateReaction.DOMAIN_A).complement()));
        assertTrue(gate.inputB().contains(new DnaSequence(AndGateReaction.DOMAIN_B)));
        assertTrue(gate.intermediate().contains(new DnaSequence(AndGateReaction.DOMAIN_B).complement()));
        assertTrue(gate.gate().contains(gate.output().complement()));

        assertThrows(IllegalArgumentException.class, () -> AndGateReaction.standard(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new AndGateReaction(
                new DnaSequence("AAAA"), gate.inputA(), gate.inputB(),
                gate.intermediate(), gate.output(), 0.02, 0.02));
    }

    @Test
    public void testAndTruthTable() {
        AndGateReaction gate = AndGateReaction.standard();
        double gateNm = 10.0, inputNm = 20.0, duration = 60.0;
        assertFalse(gate.evaluate(0, 0, gateNm, duration));
        assertFalse(gate.evaluate(inputNm, 0, gateNm, duration));
        assertFalse(gate.evaluate(0, inputNm, gateNm, duration));
        assertTrue(gate.evaluate(inputNm, inputNm, gateNm, duration));

        AndGateReaction.State s00 = gate.finalState(0, 0, gateNm, duration, 0.1);
        AndGateReaction.State s10 = gate.finalState(inputNm, 0, gateNm, duration, 0.1);
        AndGateReaction.State s11 = gate.finalState(inputNm, inputNm, gateNm, duration, 0.1);
        assertEquals(s00.outputNm(), 0.0, 1e-9);
        assertEquals(s10.outputNm(), 0.0, 1e-9);
        assertTrue(s10.intermediateNm() > 0.0);
        assertTrue(s11.outputNm() > gateNm * 0.5);
    }

    @Test
    public void testMassConservation() {
        AndGateReaction gate = AndGateReaction.standard();
        double a0 = 20, b0 = 20, g0 = 10;
        List<AndGateReaction.State> trace = gate.simulate(a0, b0, g0, 60.0, 0.1);
        for (AndGateReaction.State s : trace) {
            assertEquals(s.gateNm() + s.intermediateNm() + s.outputNm(), g0, 1e-6);
            assertTrue(s.inputANm() >= 0 && s.inputBNm() >= 0 && s.outputNm() >= 0);
        }
        assertTrue(trace.size() > 1);
        assertThrows(IllegalArgumentException.class, () -> gate.simulate(-1, 1, 1, 10, 0.1));
    }
}
