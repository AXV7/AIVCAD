package com.example.aiparamcad.layer4.simulation.physics;

import com.example.aiparamcad.layer3.modeling.topology.Shell;
import com.example.aiparamcad.layer4.simulation.*;
import com.example.aiparamcad.layer4.simulation.mesh.Mesh;

import java.util.*;

/**
 * S-N fatigue life prediction with multi-axial and variable-amplitude support.
 *
 * Methods:
 * - Basquin S-N curve with Goodman / Gerber mean stress correction
 * - Dang Van multi-axial criterion (mesoscopic shear + hydrostatic stress)
 * - Rainflow cycle counting (4-point algorithm, ASTM E1049)
 * - Miner linear cumulative damage rule
 */
public class FatigueAnalysis extends PhysicsSolver<FatigueResult> {

    @Override
    public PhysicsType getType() { return PhysicsType.FATIGUE; }

    // ── Mean stress correction mode ──
    public enum MeanStressCorrection { GOODMAN, GERBER, MORROW }
    private MeanStressCorrection correctionMode = MeanStressCorrection.GOODMAN;

    public void setMeanStressCorrection(MeanStressCorrection mode) { this.correctionMode = mode; }

    // ═══════════════════════════════════════════════════════════
    // Primary: single-load-level S-N analysis
    // ═══════════════════════════════════════════════════════════

    public FatigueResult analyze(FEAResult stressResult, double loadCycles) {
        long t0 = System.currentTimeMillis();
        int nNodes = stressResult.nodalStress.length;
        double[] cyclesToFailure = new double[nNodes];
        double[] damage = new double[nNodes];
        double minCycles = 1e15;
        int minNode = 0;

        double sigmaF = material.fatigueStrengthCoeff;
        double b = material.fatigueStrengthExponent;
        double se = material.enduranceLimit;
        double sut = material.ultimateStrength;

        for (int i = 0; i < nNodes; i++) {
            double svm = stressResult.nodalStress[i];
            double sa = svm / 2.0;
            double sm = svm / 2.0;

            double sar = correctedAmplitude(sa, sm, sut, se);
            double nf = lifeCycles(sar, sigmaF, b, se);
            cyclesToFailure[i] = nf;
            damage[i] = loadCycles / nf;
            if (nf < minCycles) { minCycles = nf; minNode = i; }
        }

        FatigueResult r = new FatigueResult();
        r.cyclesToFailure = cyclesToFailure;
        r.damageFraction = damage;
        r.minCyclesToFailure = minCycles;
        r.minLifeNode = minNode;
        r.passed = minCycles >= loadCycles;
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }

    // ═══════════════════════════════════════════════════════════
    // Multi-axial: Dang Van criterion
    // ═══════════════════════════════════════════════════════════

    /**
     * Dang Van fatigue criterion for multi-axial proportional loading.
     * Computes the mesoscopic shear stress amplitude on the critical plane
     * and checks against the torsion fatigue limit.
     *
     * @param stressTensor per-node stress {sxx, syy, szz, txy, tyz, tzx}
     * @param torsionFatigueLimit τ_f (≈ 0.5–0.577 * bending fatigue limit)
     * @return safety factor = τ_f / (τ_a + α_DV * σ_H)
     */
    public static double dangVanCriterion(double[] stressTensor, double torsionFatigueLimit) {
        double sxx = stressTensor[0], syy = stressTensor[1], szz = stressTensor[2];
        double txy = stressTensor[3], tyz = stressTensor[4], tzx = stressTensor[5];

        double sMean = (sxx + syy + szz) / 3.0;
        double hydrostatic = sMean;

        // Deviatoric stress
        double dsxx = sxx - sMean, dsyy = syy - sMean, dszz = szz - sMean;
        double J2 = 0.5 * (dsxx*dsxx + dsyy*dsyy + dszz*dszz) + txy*txy + tyz*tyz + tzx*tzx;
        double tauOcta = Math.sqrt(2.0 * J2 / 3.0);

        // Dang Van criterion: τ_oct + α_DV * σ_H ≤ τ_f
        // α_DV ≈ (3 * τ_f / σ_f') - (3/√2)
        double alphaDV = 0.3;
        double tauEq = tauOcta + alphaDV * Math.max(hydrostatic, 0);
        return tauEq > 1e-12 ? torsionFatigueLimit / tauEq : 999;
    }

    // ═══════════════════════════════════════════════════════════
    // Rainflow cycle counting (ASTM E1049 4-point algorithm)
    // ═══════════════════════════════════════════════════════════

    /** Extracted cycle: (amplitude, mean, half-cycle count = 0.5). */
    public record RainflowCycle(double amplitude, double mean, double cycles) {}

    /**
     * Rainflow count a stress-time history.
     * Returns a list of extracted cycles (each with amplitude, mean, 0.5 or 1.0 cycles).
     * Residual half-cycles are included at the end.
     */
    public static List<RainflowCycle> rainflowCount(double[] history) {
        List<RainflowCycle> cycles = new ArrayList<>();
        List<Double> peaks = extractPeaks(history);
        if (peaks.size() < 3) return cycles;

        List<Double> stack = new ArrayList<>();
        for (double p : peaks) {
            stack.add(p);
            while (stack.size() >= 4) {
                int n = stack.size();
                double s0 = stack.get(n - 4), s1 = stack.get(n - 3);
                double s2 = stack.get(n - 2), s3 = stack.get(n - 1);
                double r0 = Math.abs(s1 - s0);
                double r1 = Math.abs(s2 - s1);
                double r2 = Math.abs(s3 - s2);
                if (r1 <= r0 && r1 <= r2) {
                    double amp = r1 / 2.0;
                    double mean = (s1 + s2) / 2.0;
                    cycles.add(new RainflowCycle(amp, mean, 1.0));
                    stack.remove(n - 2);
                    stack.remove(n - 3);
                } else {
                    break;
                }
            }
        }
        // Residual half-cycles
        for (int i = 0; i < stack.size() - 1; i++) {
            double s0 = stack.get(i), s1 = stack.get(i + 1);
            double amp = Math.abs(s1 - s0) / 2.0;
            double mean = (s0 + s1) / 2.0;
            cycles.add(new RainflowCycle(amp, mean, 0.5));
        }
        return cycles;
    }

    private static List<Double> extractPeaks(double[] history) {
        List<Double> peaks = new ArrayList<>();
        peaks.add(history[0]);
        for (int i = 1; i < history.length - 1; i++) {
            if ((history[i] > history[i-1] && history[i] >= history[i+1]) ||
                (history[i] < history[i-1] && history[i] <= history[i+1])) {
                peaks.add(history[i]);
            }
        }
        peaks.add(history[history.length - 1]);
        return peaks;
    }

    // ═══════════════════════════════════════════════════════════
    // Miner cumulative damage
    // ═══════════════════════════════════════════════════════════

    /**
     * Compute cumulative fatigue damage using Miner linear rule.
     * D = Σ (n_i / N_fi). Failure when D ≥ 1.0.
     *
     * @param cycles      list of extracted Rainflow cycles
     * @param sigmaFprime fatigue strength coefficient  σ_f'
     * @param b           fatigue strength exponent
     * @param endurance   endurance limit S_e
     * @param sut         ultimate tensile strength
     * @return accumulated damage fraction and whether failure is predicted
     */
    public record MinerResult(double totalDamage, boolean failed, double estimatedLife) {}

    public MinerResult minersRule(List<RainflowCycle> cycles, double sigmaFprime, double b,
                                   double endurance, double sut) {
        double totalDamage = 0;
        for (RainflowCycle rc : cycles) {
            double sa = correctedAmplitude(rc.amplitude, rc.mean, sut, endurance);
            double nf = lifeCycles(sa, sigmaFprime, b, endurance);
            if (nf < 1e9) totalDamage += rc.cycles / nf;
        }
        double estimatedLife = totalDamage > 1e-12 ? 1.0 / totalDamage : 1e9;
        return new MinerResult(totalDamage, totalDamage >= 1.0, estimatedLife);
    }

    /**
     * Miner cumulative damage for a load spectrum (multiple load levels).
     * @param spectrum list of (stressAmplitude, stressMean, appliedCycles) triplets
     */
    public MinerResult minersSpectrum(List<double[]> spectrum) {
        double totalDamage = 0;
        double sigmaF = material.fatigueStrengthCoeff;
        double b = material.fatigueStrengthExponent;
        double se = material.enduranceLimit;
        double sut = material.ultimateStrength;
        for (double[] block : spectrum) {
            double sa = correctedAmplitude(block[0], block[1], sut, se);
            double nf = lifeCycles(sa, sigmaF, b, se);
            if (nf < 1e9) totalDamage += block[2] / nf;
        }
        double life = totalDamage > 1e-12 ? 1.0 / totalDamage : 1e9;
        return new MinerResult(totalDamage, totalDamage >= 1.0, life);
    }

    // ═══════════════════════════════════════════════════════════
    // Internal helpers
    // ═══════════════════════════════════════════════════════════

    private double correctedAmplitude(double sa, double sm, double sut, double se) {
        return switch (correctionMode) {
            case GOODMAN -> (1 - sm / sut) > 0.01 ? sa / (1 - sm / sut) : sa * 100;
            case GERBER  -> (1 - (sm/sut)*(sm/sut)) > 0.01 ? sa / (1 - (sm/sut)*(sm/sut)) : sa * 100;
            case MORROW  -> {
                double sf = material.fatigueStrengthCoeff;
                double denom = 1 - sm / sf;
                yield Math.abs(denom) > 0.01 ? sa / denom : sa * 100;
            }
        };
    }

    private double lifeCycles(double corrAmplitude, double sigmaF, double b, double se) {
        if (corrAmplitude < se) return 1e9;
        return Math.max(1, 0.5 * Math.pow(corrAmplitude / sigmaF, 1.0 / b));
    }

    // ═══════════════════════════════════════════════════════════
    // PhysicsSolver contract
    // ═══════════════════════════════════════════════════════════

    @Override
    public FatigueResult solve(Shell shell, List<LoadCase> loadCases) {
        long t0 = System.currentTimeMillis();

        PhysicsSimulator sim = new PhysicsSimulator();
        FEAResult stressResult = sim.simulate(shell, material, loadCases, config);

        this.nNodes = stressResult.nodeCount;

        FatigueResult r = analyze(stressResult, 1);
        r.solveTimeMs = System.currentTimeMillis() - t0;
        return r;
    }
}
