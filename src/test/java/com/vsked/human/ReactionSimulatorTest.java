package com.vsked.human;

import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

public class ReactionSimulatorTest {

    @Test
    public void testHybridization() {
        ReactionSimulator sim = new ReactionSimulator();
        DnaSequence seq = new DnaSequence("ACGTACGTACGT");
        assertEquals(sim.simulateHybridization(seq, seq.reverseComplement()), 12);
        assertTrue(sim.simulateHybridization(seq, seq.complement()) < 3);
        assertEquals(sim.simulateHybridization(new DnaSequence("A"), new DnaSequence("T")), 1);
        assertEquals(sim.simulateHybridization(DnaSequence.empty(), seq), 0);
    }

    @Test
    public void testAndGateViaSimulator() {
        AndGateReaction gate = AndGateReaction.standard();
        ReactionSimulator sim = new ReactionSimulator();
        assertEquals(sim.simulateAndGate(gate, 0, 20, 10, 60), 0.0, 1e-9);
        assertEquals(sim.simulateAndGate(gate, 20, 0, 10, 60), 0.0, 1e-9);
        assertTrue(sim.simulateAndGate(gate, 20, 20, 10, 60) > 5.0);
    }
}
