package com.example.aiparamcad.pipeline;

import com.example.aiparamcad.layer4.simulation.Material;

/** 流水线全局配置 */
public class PipelineConfig {
    /** 是否交互模式 (等待用户选择方案) */
    public boolean interactive = true;
    /** AI 后端: "rule" | "deepseek" | "openai" | "local" (自动从 ai-config.xml 读取) */
    public String aiBackend = "deepseek";
    /** 优化最大时间 ms */
    public long maxOptimizationTimeMs = 10_000;
    /** FEA 反馈循环最大次数 */
    public int maxIterationLoops = 3;
    /** 默认材料 */
    public Material defaultMaterial = Material.STEEL_AISI_1020;
    /** STEP 输出路径 */
    public String outputPath = "output.step";

    public static PipelineConfig defaults() {
        return new PipelineConfig();
    }

    public PipelineConfig withOutput(String path) {
        this.outputPath = path;
        return this;
    }

    public PipelineConfig withAiBackend(String backend) {
        this.aiBackend = backend;
        return this;
    }

    public PipelineConfig withMaterial(Material mat) {
        this.defaultMaterial = mat;
        return this;
    }
}
