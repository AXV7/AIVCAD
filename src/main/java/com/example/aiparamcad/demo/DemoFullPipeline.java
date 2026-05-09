package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.DesignAnalyzer;
import com.example.aiparamcad.layer1.analysis.llm.AIConfig;
import com.example.aiparamcad.layer1.analysis.llm.DeepSeekAnalyzer;
import com.example.aiparamcad.layer4.simulation.PhysicsSimulator;
import com.example.aiparamcad.pipeline.DesignPipeline;
import com.example.aiparamcad.pipeline.PipelineConfig;
import com.example.aiparamcad.pipeline.PipelineResult;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Scanner;

/**
 * End-to-end demo:
 * natural language requirement -> AI proposal -> optimization -> B-Rep model -> optional FEA -> STEP export.
 */
public class DemoFullPipeline {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    public static void main(String[] args) {
        boolean runFea = Arrays.asList(args).contains("--fea");
        String userInput = extractRequirement(args);

        if (userInput.isBlank()) {
            System.out.println("=== AI-ParamCAD 完整流水线演示 ===");
            System.out.println("输入机械设计需求后，将自动完成方案生成、优化、建模和 STEP 导出。");
            System.out.println("如需启用真实 FEA，可在命令后追加 --fea。");
            System.out.println();
            System.out.print("请输入机械设计需求:\n> ");
            userInput = new Scanner(System.in).nextLine().trim();
        }

        if (userInput.isBlank()) {
            System.out.println("未输入需求，已退出。");
            return;
        }

        String outputPath = defaultOutputPath();
        System.out.println();
        System.out.println("=== 开始完整流水线 ===");
        System.out.println("需求: " + userInput);
        System.out.println("FEA: " + (runFea ? "启用" : "跳过真实求解（快速演示模式）"));
        System.out.println("输出: " + new File(outputPath).getAbsolutePath());
        System.out.println();

        PipelineResult result = executeOnce(userInput, outputPath, defaultAnalyzer(), runFea);
        System.out.println(result);

        if (result.success) {
            File out = new File(result.outputPath);
            System.out.printf("STEP 文件: %s%n", out.getAbsolutePath());
            System.out.printf("文件大小: %.1f KB%n", out.length() / 1024.0);
        } else {
            System.err.println("流水线失败: " + result.message);
        }
    }

    static PipelineResult executeOnce(String userInput, String outputPath,
                                      DesignAnalyzer analyzer, boolean runFea) {
        DesignPipeline pipeline = new DesignPipeline()
                .withAnalyzer(analyzer);
        if (runFea) {
            pipeline.withPhysics(new PhysicsSimulator());
        }

        PipelineConfig config = PipelineConfig.defaults()
                .withOutput(outputPath);
        config.interactive = false;

        return pipeline.execute(config, userInput);
    }

    static String defaultOutputPath() {
        return "output_parts/full_pipeline_" + LocalDateTime.now().format(FILE_TS) + ".step";
    }

    private static DesignAnalyzer defaultAnalyzer() {
        return DeepSeekAnalyzer.fromConfig(AIConfig.load());
    }

    private static String extractRequirement(String[] args) {
        StringBuilder sb = new StringBuilder();
        for (String arg : args) {
            if ("--fea".equals(arg)) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(arg);
        }
        return sb.toString().trim();
    }
}
