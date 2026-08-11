package org.example.maguabackground.tool.mcp;

import jakarta.annotation.PreDestroy;
import org.example.maguabackground.tool.ToolRegistry;
import org.example.maguabackground.util.AppHome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 启动时扫描 mcp-servers/* /mcp.json，拉起 MCP 并将工具注册进 ToolRegistry。
 */
@Component
public class McpBootstrap {

    private static final Logger log = LoggerFactory.getLogger(McpBootstrap.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ToolRegistry toolRegistry;
    private final List<McpClient> clients = new ArrayList<>();

    public McpBootstrap(ToolRegistry toolRegistry) {
        this.toolRegistry = toolRegistry;
        scanAndRegister();
    }

    private void scanAndRegister() {
        Path home = AppHome.resolve();
        Path serversDir = home.resolve("mcp-servers");
        log.info("MCP 安装根目录: {}", home);

        if (!Files.isDirectory(serversDir)) {
            log.info("未找到 mcp-servers 目录，跳过 MCP 加载: {}", serversDir);
            return;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(serversDir)) {
            for (Path serverDir : stream) {
                if (!Files.isDirectory(serverDir)) {
                    continue;
                }
                Path mcpJson = serverDir.resolve("mcp.json");
                if (!Files.isRegularFile(mcpJson)) {
                    continue;
                }
                try {
                    loadOne(home, serverDir, mcpJson);
                } catch (Exception e) {
                    log.error("加载 MCP 失败，已跳过: {} — {}", serverDir.getFileName(), e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("扫描 mcp-servers 失败: {}", e.getMessage(), e);
        }
    }

    private void loadOne(Path home, Path serverDir, Path mcpJson) throws Exception {
        McpServerConfig config = JSON.readValue(Files.readString(mcpJson), McpServerConfig.class);
        if (config == null || !config.isEnabled()) {
            log.info("MCP 已禁用或不完整，跳过: {}", mcpJson);
            return;
        }

        String serverName = config.getName();
        if (serverName == null || serverName.isBlank()) {
            serverName = serverDir.getFileName().toString();
        }
        serverName = serverName.replaceAll("[^a-zA-Z0-9_-]", "_");


        if (config.getCommand() == null || config.getCommand().isBlank()) {
            throw new IllegalStateException("mcp.json 缺少 command");
        }
        String command = AppHome.resolvePath(home, config.getCommand()).toString();


        List<String> args = new ArrayList<>();
        if (config.getArgs() != null) {
            for (String arg : config.getArgs()) {
                args.add(AppHome.resolveArg(home, arg));
            }
        }

        McpClient client = new McpClient(serverName);
        client.start(command, args);
        clients.add(client);

        JsonNode listResult = client.listTools();
        JsonNode tools = listResult.path("tools");
        int count = 0;
        if (tools.isArray()) {
            for (JsonNode tool : tools) {
                McpToolAdapter adapter = new McpToolAdapter(client, serverName, tool);
                toolRegistry.register(adapter);
                count++;
                log.info("已注册 MCP 工具: {}", adapter.name());
            }
        }
        log.info("MCP server [{}] 启动成功，注册 {} 个工具", serverName, count);
    }

    @PreDestroy
    public void shutdown() {
        for (McpClient client : clients) {
            try {
                client.close();
            } catch (Exception e) {
                log.warn("关闭 MCP[{}] 失败: {}", client.getServerId(), e.getMessage());
            }
        }
        clients.clear();
    }
}
