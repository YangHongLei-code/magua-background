package org.example.maguabackground.tool.mcp;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通用 MCP stdio 客户端（对所有 Server 同一套握手与调用）。
 * 单线程使用：同一时刻只发一个请求、读一条响应。
 */
public class McpClient implements AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final String serverId;

    private Process process;
    /** 写入 MCP 的 stdin（我写 → MCP 读） */
    private BufferedWriter toMcp;
    /** 读取 MCP 的 stdout（MCP 写 → 我读） */
    private BufferedReader fromMcp;

    public McpClient(String serverId) {
        this.serverId = serverId;
    }

    public String getServerId() {
        return serverId;
    }

    public void start( String command, List<String> args) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(command);
        if (args != null) {
            cmd.addAll(args);
        }

        ProcessBuilder pb = new ProcessBuilder(cmd);

        pb.redirectError(ProcessBuilder.Redirect.DISCARD);

        process = pb.start();
        toMcp = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        fromMcp = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));

        ObjectNode initParams = JSON.createObjectNode();
        initParams.put("protocolVersion", "2024-11-05");
        initParams.set("capabilities", JSON.createObjectNode());
        ObjectNode clientInfo = JSON.createObjectNode();
        clientInfo.put("name", "magua");
        clientInfo.put("version", "0.0.1");
        initParams.set("clientInfo", clientInfo);
        request("initialize", initParams);

        ObjectNode initialized = JSON.createObjectNode();
        initialized.put("jsonrpc", "2.0");
        initialized.put("method", "notifications/initialized");
        initialized.set("params", JSON.createObjectNode());
        write(initialized);
    }

    public JsonNode listTools() throws Exception {
        return request("tools/list", JSON.createObjectNode());
    }

    public JsonNode callTool(String name, JsonNode arguments) throws Exception {
        ObjectNode params = JSON.createObjectNode();
        params.put("name", name);
        params.set("arguments", arguments == null ? JSON.createObjectNode() : arguments);
        return request("tools/call", params);
    }

    @Override
    public void close() {
        try {
            if (toMcp != null) {
                toMcp.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (fromMcp != null) {
                fromMcp.close();
            }
        } catch (Exception ignored) {
        }
        if (process != null) {
            process.destroy();
            try {
                process.waitFor();
            } catch (Exception ignored) {
            }
        }
    }

    private JsonNode request(String method, JsonNode params) throws Exception {
        ObjectNode msg = JSON.createObjectNode();
        msg.put("jsonrpc", "2.0");
        msg.put("id", 1);
        msg.put("method", method);
        msg.set("params", params);
        write(msg);

        while (true) {
            String line = fromMcp.readLine();
            if (line == null) {
                throw new IllegalStateException("MCP[" + serverId + "] stdout 关闭，未收到响应");
            }
            line = line.trim();
            if (!line.startsWith("{")) {
                continue;
            }
            JsonNode node = JSON.readTree(line);
            if (node.has("error")) {
                throw new IllegalStateException("MCP[" + serverId + "] error: " + node.get("error"));
            }
            return node.get("result");
        }
    }

    private void write(JsonNode msg) throws Exception {
        toMcp.write(JSON.writeValueAsString(msg));
        toMcp.write('\n');
        toMcp.flush();
    }
}
