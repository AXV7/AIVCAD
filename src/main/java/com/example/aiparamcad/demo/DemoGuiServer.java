package com.example.aiparamcad.demo;

import com.example.aiparamcad.layer1.analysis.DesignAnalyzer;
import com.example.aiparamcad.layer1.analysis.llm.AIConfig;
import com.example.aiparamcad.layer1.analysis.llm.DeepSeekAnalyzer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;

public class DemoGuiServer {

    private static final int DEFAULT_PORT = 8088;

    private final ObjectMapper mapper = new ObjectMapper();
    private final GuiPipelineService pipelineService;
    private final Path outputDir;

    public DemoGuiServer(GuiPipelineService pipelineService, Path outputDir) {
        this.pipelineService = pipelineService;
        this.outputDir = outputDir;
    }

    public static void main(String[] args) throws Exception {
        int port = parsePort(args);
        Path outputDir = Path.of("output_parts");
        Files.createDirectories(outputDir);

        DesignAnalyzer analyzer = DeepSeekAnalyzer.fromConfig(AIConfig.load());
        DemoGuiServer app = new DemoGuiServer(new GuiPipelineService(analyzer, outputDir, false), outputDir);
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/health", app::handleHealth);
        server.createContext("/api/run", app::handleRun);
        server.createContext("/outputs", app::handleOutputFile);
        server.createContext("/", app::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        String url = "http://localhost:" + port;
        System.out.println("AI-ParamCAD GUI 已启动: " + url);
        System.out.println("按 Ctrl+C 停止服务。");
        openBrowser(url);
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        writeJson(exchange, 200, Map.of("ok", true));
    }

    private void handleRun(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            writeJson(exchange, 405, Map.of("success", false, "message", "POST required"));
            return;
        }

        try {
            GuiRunRequest request = mapper.readValue(exchange.getRequestBody(), GuiRunRequest.class);
            if (request.requirement == null || request.requirement.isBlank()) {
                writeJson(exchange, 400, Map.of("success", false, "message", "需求不能为空"));
                return;
            }
            GuiPipelineService.GuiRunResponse response =
                    pipelineService.runDesign(request.requirement.trim(), request.runFea);
            writeJson(exchange, response.success ? 200 : 500, response);
        } catch (Exception e) {
            writeJson(exchange, 500, Map.of("success", false, "message", e.getMessage()));
        }
    }

    private void handleOutputFile(HttpExchange exchange) throws IOException {
        String prefix = "/outputs/";
        String path = exchange.getRequestURI().getPath();
        if (!path.startsWith(prefix) || path.length() <= prefix.length()) {
            writeText(exchange, 404, "Not found", "text/plain; charset=utf-8");
            return;
        }

        String fileName = Path.of(path.substring(prefix.length())).getFileName().toString();
        Path file = outputDir.resolve(fileName).normalize();
        if (!file.startsWith(outputDir.normalize()) || !Files.exists(file)) {
            writeText(exchange, 404, "Not found", "text/plain; charset=utf-8");
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", "application/step");
        exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        exchange.sendResponseHeaders(200, Files.size(file));
        try (OutputStream os = exchange.getResponseBody()) {
            Files.copy(file, os);
        }
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        String resource = "gui" + path;

        try (InputStream is = DemoGuiServer.class.getClassLoader().getResourceAsStream(resource)) {
            if (is == null) {
                writeText(exchange, 404, "Not found", "text/plain; charset=utf-8");
                return;
            }
            byte[] bytes = is.readAllBytes();
            String contentType = URLConnection.guessContentTypeFromName(resource);
            if (contentType == null) contentType = "application/octet-stream";
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private void writeJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void writeText(HttpExchange exchange, int status, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static int parsePort(String[] args) {
        for (String arg : args) {
            if (arg.startsWith("--port=")) {
                return Integer.parseInt(arg.substring("--port=".length()));
            }
        }
        return DEFAULT_PORT;
    }

    private static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ignored) {
            // The URL is printed above; browser auto-open is only a convenience.
        }
    }

    public static class GuiRunRequest {
        public String requirement;
        public boolean runFea;
    }
}
