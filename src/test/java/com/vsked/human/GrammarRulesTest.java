package com.vsked.human;

import org.testng.annotations.Test;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class GrammarRulesTest {

    @Test
    public void testThermodynamics() {
        assertEquals(Thermodynamics.gcContent(new DnaSequence("ACGT")), 0.5, 1e-9);
        assertEquals(Thermodynamics.meltingTemperatureWallace(new DnaSequence("ACGT")), 12.0, 1e-9);
        // GC 含量越高 Tm 越高
        DnaSequence atRich = new DnaSequence("AAAATTTTAAAATTTT");
        DnaSequence gcRich = new DnaSequence("GGGGCCCCGGGGCCCC");
        assertTrue(Thermodynamics.meltingTemperature(gcRich, 50, 250)
                > Thermodynamics.meltingTemperature(atRich, 50, 250));
        // 盐浓度越高 Tm 越高
        assertTrue(Thermodynamics.meltingTemperature(gcRich, 100, 250)
                > Thermodynamics.meltingTemperature(gcRich, 10, 250));
        assertTrue(Thermodynamics.isSelfComplementary(new DnaSequence("ACGT")));
        assertFalse(Thermodynamics.isSelfComplementary(new DnaSequence("AACG")));
        // 明显发夹的 ΔG 为负
        assertTrue(Thermodynamics.hairpinFreeEnergy(
                new DnaSequence("GCTAGCTAGGCTTTTTAGCCTAGCTAGC"), 6) < 0);
        assertEquals(Thermodynamics.hairpinFreeEnergy(new DnaSequence("AAAAAAAAAAAA"), 6), 0.0, 1e-9);
    }

    @Test
    public void testGradedConstraints() {
        GrammarRules rules = new GrammarRules();
        DnaSequence bad = new DnaSequence("AAAAAAAAAACCCCGGGGTTTT"); // 长同聚物 + GC 异常
        ValidationReport def = rules.validate(bad);
        assertTrue(def.hasErrors());
        assertTrue(def.getErrors().stream().anyMatch(v -> v.rule().equals("同聚物")));
        assertTrue(def.getWarnings().stream().anyMatch(v -> v.rule().equals("GC含量")));

        ValidationReport relaxed = rules.validate(bad, ConstraintPolicy.relaxed());
        assertTrue(relaxed.isOk());
        assertFalse(relaxed.hasWarnings());

        ValidationReport strict = rules.validate(bad, ConstraintPolicy.strict());
        assertTrue(strict.hasErrors());
        assertTrue(strict.getErrors().size() >= 2);

        ValidationReport clean = rules.validate(new DnaSequence("AACGTTAGCCATGCTGACTA"));
        assertTrue(clean.isOk());
        assertTrue(clean.getViolations().isEmpty());
    }

    @Test
    public void testPolicyImmutability() {
        ConstraintPolicy base = ConstraintPolicy.defaultPolicy();
        ConstraintPolicy custom = base.withHomopolymer(2, 3, ConstraintLevel.WARNING);
        assertEquals(base.getMaxHomopolymer(), 4);
        assertEquals(base.getHardHomopolymer(), 8);
        assertEquals(custom.getMaxHomopolymer(), 2);
        assertEquals(custom.getHardHomopolymer(), 3);
        assertEquals(custom.getHomopolymerLevel(), ConstraintLevel.WARNING);
        assertEquals(base.getHomopolymerLevel(), ConstraintLevel.WARNING);
        assertEquals(custom.withSalt(100, 500).getNaM(), 100.0, 1e-9);
        assertEquals(base.getNaM(), 50.0, 1e-9);
        ConstraintPolicy tuned = base.withGcRange(0.35, 0.65, ConstraintLevel.INFO)
                .withHairpin(5, -4.0, ConstraintLevel.ERROR)
                .withTmRange(40.0, 80.0, ConstraintLevel.WARNING);
        assertEquals(tuned.getMinGc(), 0.35, 1e-9);
        assertEquals(tuned.getMinHairpinStem(), 5);
        assertEquals(tuned.getMaxTmC(), 80.0, 1e-9);
        assertEquals(base.getMinGc(), 0.40, 1e-9);
    }

    @Test
    public void testLegacyChecks() {
        GrammarRules rules = new GrammarRules();
        assertTrue(rules.checkGcContent(new DnaSequence("ACGT"), 0.4, 0.6));
        assertTrue(rules.checkHomopolymer(new DnaSequence("AACCTT"), 2));
        assertFalse(rules.checkHomopolymer(new DnaSequence("AAACCTT"), 2));
        assertFalse(rules.checkPalindrome(new DnaSequence("ACGT"), 2));
        assertTrue(rules.checkPalindrome(new DnaSequence("ACGT"), 6));
    }
}
