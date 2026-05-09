package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer4.simulation.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class FatigueAnalysisTest {

    @Test
    void rainflowSimpleReversal() {
        // Simple fully-reversed sine wave (10 points, ±1)
        double[] history = {0, 1, 0, -1, 0, 1, 0, -1, 0, 1, 0, -1, 0};
        List<FatigueAnalysis.RainflowCycle> cycles = FatigueAnalysis.rainflowCount(history);

        assertThat(cycles).isNotEmpty();
        double totalCycles = cycles.stream().mapToDouble(FatigueAnalysis.RainflowCycle::cycles).sum();
        assertThat(totalCycles).isGreaterThan(1.0);
    }

    @Test
    void rainflowConstantSignal() {
        double[] history = {5, 5, 5, 5, 5};
        List<FatigueAnalysis.RainflowCycle> cycles = FatigueAnalysis.rainflowCount(history);
        // Constant signal produces minimal cycles
        double totalCycles = cycles.stream().mapToDouble(FatigueAnalysis.RainflowCycle::cycles).sum();
        assertThat(totalCycles).isGreaterThanOrEqualTo(0);
    }

    @Test
    void rainflowExtractedCycleHasCorrectAmplitude() {
        // Sequence with a clear inner cycle: 0→3→1→4
        // Inner reversal: 3→1 (amplitude=1)
        double[] history = {0, 3, 1, 4};
        List<FatigueAnalysis.RainflowCycle> cycles = FatigueAnalysis.rainflowCount(history);

        boolean foundCycle = false;
        for (var c : cycles) {
            if (Math.abs(c.amplitude() - 1.0) < 0.01) {
                foundCycle = true;
                assertThat(c.mean()).isCloseTo(2.0, within(0.01)); // mean of 3 and 1
            }
        }
        assertThat(foundCycle).isTrue();
    }

    @Test
    void minersRuleNoDamageBelowEndurance() {
        FatigueAnalysis fa = new FatigueAnalysis();
        // All cycles below endurance limit → zero damage
        List<FatigueAnalysis.RainflowCycle> cycles = List.of(
                new FatigueAnalysis.RainflowCycle(10, 0, 1e6) // amplitude 10, well below Se≈170
        );
        // Using Steel-like properties: σ_f'=900, b=-0.1, Se=170, Sut=400
        var result = fa.minersRule(cycles, 900, -0.1, 170, 400);

        assertThat(result.totalDamage()).isCloseTo(0, within(1e-6));
        assertThat(result.failed()).isFalse();
    }

    @Test
    void minersRuleAccumulatesDamage() {
        FatigueAnalysis fa = new FatigueAnalysis();
        // 1000 cycles at amplitude=500 (above Se), Steel properties
        List<FatigueAnalysis.RainflowCycle> cycles = List.of(
                new FatigueAnalysis.RainflowCycle(500, 0, 1000)
        );
        var result = fa.minersRule(cycles, 900, -0.1, 170, 400);

        assertThat(result.totalDamage()).isGreaterThan(0);
    }

    @Test
    void minersSpectrumAccumulatesDamage() {
        FatigueAnalysis fa = new FatigueAnalysis();
        fa.setMeanStressCorrection(FatigueAnalysis.MeanStressCorrection.GOODMAN);
        fa.material = Material.STEEL_AISI_1020;

        // Spectrum: {amplitude, mean, nCycles}
        List<double[]> spectrum = List.of(
                new double[]{200, 50, 5000},  // medium cycles
                new double[]{400, 100, 100}    // high cycles
        );
        var result = fa.minersSpectrum(spectrum);

        assertThat(result.totalDamage()).isGreaterThan(0);
    }

    @Test
    void dangVanCriterionTorsionVsTension() {
        // Pure torsion: τ_xy = 200, all other stress = 0
        double[] pureShear = {0, 0, 0, 200, 0, 0};
        double sfShear = FatigueAnalysis.dangVanCriterion(pureShear, 180);

        // Uniaxial tension: σ_xx = 350
        double[] uniaxial = {350, 0, 0, 0, 0, 0};
        double sfUniaxial = FatigueAnalysis.dangVanCriterion(uniaxial, 180);

        // Both should compute valid safety factors
        assertThat(sfShear).isGreaterThan(0);
        assertThat(sfUniaxial).isGreaterThan(0);
        assertThat(Double.isFinite(sfShear)).isTrue();
        assertThat(Double.isFinite(sfUniaxial)).isTrue();
    }

    @Test
    void dangVanCriterionZeroStress() {
        double[] zero = {0, 0, 0, 0, 0, 0};
        double sf = FatigueAnalysis.dangVanCriterion(zero, 180);
        assertThat(sf).isGreaterThan(100); // near-infinite safety factor
    }

    @Test
    void goodmanVsGerberCorrection() {
        FatigueAnalysis faGoodman = new FatigueAnalysis();
        faGoodman.setMeanStressCorrection(FatigueAnalysis.MeanStressCorrection.GOODMAN);

        FatigueAnalysis faGerber = new FatigueAnalysis();
        faGerber.setMeanStressCorrection(FatigueAnalysis.MeanStressCorrection.GERBER);

        // At high mean stress, Gerber is more optimistic (less conservative) than Goodman
        List<FatigueAnalysis.RainflowCycle> cyclesHighMean = List.of(
                new FatigueAnalysis.RainflowCycle(100, 350, 1000) // high mean = 350 MPa
        );

        var goodmanResult = faGoodman.minersRule(cyclesHighMean, 900, -0.1, 170, 400);
        var gerberResult = faGerber.minersRule(cyclesHighMean, 900, -0.1, 170, 400);

        // Gerber should predict less damage at high mean stress
        assertThat(gerberResult.totalDamage()).isLessThan(goodmanResult.totalDamage());
    }
}
