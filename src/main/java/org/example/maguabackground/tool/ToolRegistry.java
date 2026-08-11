package org.example.maguabackground.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地 Java 工具（构造注入）+ MCP 工具（运行时 register）统一注册表。
 */
@Component
public class ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(ToolRegistry.class);

    private final Map<String, AgentTool> tools = new ConcurrentHashMap<>();
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public ToolRegistry(List<AgentTool> localTools) {
        if (localTools != null) {
            for (AgentTool tool : localTools) {
                register(tool);
            }
        }
        log.info("本地 Java 工具已加载 {} 个", tools.size());
    }

    public void register(AgentTool tool) {
        if (tool == null || tool.name() == null || tool.name().isBlank()) {
            return;
        }
        AgentTool prev = tools.put(tool.name(), tool);
        if (prev != null) {
            log.warn("工具名冲突，已覆盖: {}", tool.name());
        }
    }

    public JsonNode allToolSchemas() {
        ArrayNode array = jsonMapper.createArrayNode();
        for (AgentTool tool : tools.values()) {
            ObjectNode wrapper = jsonMapper.createObjectNode();
            wrapper.put("type", "function");
            wrapper.set("function", tool.schema());
            array.add(wrapper);
        }
        return array;
    }

    public String execute(String name, JsonNode args) {
        AgentTool tool = tools.get(name);
        if (tool == null) {
            return "未知工具: " + name;
        }
        return tool.execute(args);
    }
}
