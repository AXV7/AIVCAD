package com.example.aiparamcad.layer3.modeling.parametric.constraint;

import com.example.aiparamcad.layer3.modeling.parametric.sketch.*;

import java.util.*;

/**
 * 2D 约束求解器：Newton-Raphson 迭代求解。
 *
 * 变量：每个自由点的 (x, y) 坐标
 * 对每个约束（可能含多个残差分量）计算残差和雅可比矩阵行，
 * 解 J·Δ = -F，更新变量直到收敛。
 */
public class ConstraintSolver {

    private static final int MAX_ITERATIONS = 100;
    private static final double CONVERGENCE_TOL = 1e-6;
    private static final double DAMPING = 1.0;

    /**
     * 求解草图约束，返回是否收敛。
     */
    public boolean solve(Sketch sketch, List<Constraint> constraints) {
        List<SketchPoint> freePoints = sketch.getFreePoints();
        int numVars = freePoints.size() * 2;

        if (numVars == 0 || constraints.isEmpty()) return true;

        // 统计总残差行数
        int totalResiduals = 0;
        for (Constraint con : constraints) {
            totalResiduals += con.residualCount();
        }
        if (totalResiduals == 0) return true;

        // 构建变量索引映射
        Map<SketchPoint, Integer> varIndex = new HashMap<>();
        for (int i = 0; i < freePoints.size(); i++) {
            varIndex.put(freePoints.get(i), i * 2);
        }

        // 储存变量值
        double[] vars = new double[numVars];
        for (int i = 0; i < freePoints.size(); i++) {
            vars[i * 2] = freePoints.get(i).getX();
            vars[i * 2 + 1] = freePoints.get(i).getY();
        }

        for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
            double[] residual = new double[totalResiduals];
            double[][] jacobian = new double[totalResiduals][numVars];

            // 计算残差和雅可比矩阵，处理多残差约束
            int row = 0;
            for (Constraint con : constraints) {
                int rc = con.residualCount();
                for (int r = 0; r < rc; r++) {
                    residual[row] = con.evaluate(r);

                    double[] grad = new double[numVars];
                    con.accumulateGradient(r, varIndex, grad);
                    jacobian[row] = grad;
                    row++;
                }
            }

            // 检查收敛
            double maxErr = 0;
            for (double r : residual) {
                if (Math.abs(r) > maxErr) maxErr = Math.abs(r);
            }
            if (maxErr < CONVERGENCE_TOL) {
                applySolution(freePoints, vars);
                return true;
            }

            // 解 J·Δ = -F（使用正规方程 J^T·J·Δ = -J^T·F）
            double[] delta = solveLeastSquares(jacobian, residual, numVars, totalResiduals);
            if (delta == null) return false; // 奇异系统

            // 应用更新
            double updateMax = 0;
            for (int i = 0; i < numVars; i++) {
                vars[i] += DAMPING * delta[i];
                if (Math.abs(delta[i]) > updateMax) updateMax = Math.abs(delta[i]);
            }

            // 同步到 SketchPoint，使下一次迭代的 evaluate() 读取最新位置
            applySolution(freePoints, vars);

            if (updateMax < CONVERGENCE_TOL) {
                return true;
            }
        }

        // 达到最大迭代次数，应用最后的解
        applySolution(freePoints, vars);
        return false;
    }

    /**
     * 最小二乘求解：min ||J·Δ + F||²
     * 使用正规方程 J^T·J·Δ = -J^T·F，加自适应 Tikhonov 正则化。
     * 当系统奇异时递增 lambda 重试，避免直接放弃。
     */
    private double[] solveLeastSquares(double[][] J, double[] F, int n, int m) {
        double[][] A = new double[n][n];
        double[] b = new double[n];

        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                double jij = J[i][j];
                if (Math.abs(jij) < 1e-15) continue;
                for (int k = 0; k < n; k++) {
                    double jik = J[i][k];
                    if (Math.abs(jik) < 1e-15) continue;
                    A[j][k] += jij * jik;
                }
                b[j] -= jij * F[i];
            }
        }

        // 自适应 Tikhonov 正则化：从极小值开始，遇奇异递增
        double[] lambdas = {1e-10, 1e-8, 1e-6, 1e-4, 1e-3, 1e-2};
        for (double lambda : lambdas) {
            // 复制 A 以避免污染
            double[][] Areg = new double[n][n];
            for (int i = 0; i < n; i++) {
                System.arraycopy(A[i], 0, Areg[i], 0, n);
                Areg[i][i] += lambda;
            }
            double[] result = solveLinear(Areg, b, n);
            if (result != null) return result;
        }

        // 最后手段：伪逆方向 —— 沿负梯度方向走一步
        double[] gradDesc = new double[n];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < n; j++) {
                gradDesc[j] -= J[i][j] * F[i];
            }
        }
        double norm = 0;
        for (double v : gradDesc) norm += v * v;
        if (norm < 1e-15) return null;
        norm = Math.sqrt(norm);
        for (int i = 0; i < n; i++) gradDesc[i] /= norm;
        return gradDesc; // 返回单位梯度下降方向作为最终兜底
    }

    /**
     * 高斯消元求解 A·x = b。
     */
    private double[] solveLinear(double[][] A, double[] b, int n) {
        double[][] aug = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(A[i], 0, aug[i], 0, n);
            aug[i][n] = b[i];
        }

        // 前向消元
        for (int col = 0; col < n; col++) {
            // 列主元选择
            int pivotRow = col;
            double maxVal = Math.abs(aug[col][col]);
            for (int row = col + 1; row < n; row++) {
                if (Math.abs(aug[row][col]) > maxVal) {
                    maxVal = Math.abs(aug[row][col]);
                    pivotRow = row;
                }
            }

            if (maxVal < 1e-12) return null; // 奇异

            // 交换行
            if (pivotRow != col) {
                double[] tmp = aug[col];
                aug[col] = aug[pivotRow];
                aug[pivotRow] = tmp;
            }

            // 消元
            for (int row = col + 1; row < n; row++) {
                double factor = aug[row][col] / aug[col][col];
                for (int j = col; j <= n; j++) {
                    aug[row][j] -= factor * aug[col][j];
                }
            }
        }

        // 回代
        double[] x = new double[n];
        for (int i = n - 1; i >= 0; i--) {
            double sum = aug[i][n];
            for (int j = i + 1; j < n; j++) {
                sum -= aug[i][j] * x[j];
            }
            x[i] = sum / aug[i][i];
        }
        return x;
    }

    private void applySolution(List<SketchPoint> freePoints, double[] vars) {
        for (int i = 0; i < freePoints.size(); i++) {
            freePoints.get(i).setPosition(vars[i * 2], vars[i * 2 + 1]);
        }
    }

    /**
     * 便捷方法：创建求解器并对草图求解。
     */
    public static boolean solve(Sketch sketch, Constraint... constraints) {
        return new ConstraintSolver().solve(sketch, Arrays.asList(constraints));
    }
}
