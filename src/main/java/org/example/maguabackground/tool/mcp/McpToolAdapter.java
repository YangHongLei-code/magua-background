package org.example.maguabackground.tool.mcp;

import org.example.maguabackground.tool.AgentTool;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 把单个 MCP tool 适配成 AgentTool，供 ToolRegistry / DeepSeek 使用。
 */
public class McpToolAdapter implements AgentTool {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final McpClient client;
    private final String registeredName;
    private final String mcpToolName;
    private final JsonNode schema;

    public McpToolAdapter(McpClient client, String serverId, JsonNode mcpTool) {
        this.client = client;
        this.mcpToolName = mcpTool.path("name").asText();
        this.registeredName = serverId + "__" + sanitize(mcpToolName);
        this.schema = toDeepSeekSchema(registeredName, mcpTool);
    }

    @Override
    public String name() {
        return registeredName;
    }

    @Override
    public JsonNode schema() {
        return schema;
    }

    @Override
    public String execute(JsonNode arguments) {
        try {
            JsonNode result = client.callTool(mcpToolName, arguments);
            return formatResult(result);
        } catch (Exception e) {
            return "MCP 工具调用失败 (" + registeredName + "): " + e.getMessage();
        }
    }

    private static String sanitize(String name) {
        return name.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static JsonNode toDeepSeekSchema(String name, JsonNode mcpTool) {
        ObjectNode schema = JSON.createObjectNode();
        schema.put("name", name);
        schema.put("description", mcpTool.path("description").asText(name));
        JsonNode inputSchema = mcpTool.get("inputSchema");
        if (inputSchema != null && !inputSchema.isNull() && inputSchema.isObject()) {
            ObjectNode parameters = (ObjectNode) inputSchema.deepCopy();
            parameters.remove("$schema");
            schema.set("parameters", parameters);
        } else {
            ObjectNode parameters = JSON.createObjectNode();
            parameters.put("type", "object");
            parameters.set("properties", JSON.createObjectNode());
            schema.set("parameters", parameters);
        }
        return schema;
    }

    private static String formatResult(JsonNode result) {
        if (result == null || result.isNull()) {
            return "";
        }
        JsonNode content = result.get("content");
        if (content != null && content.isArray()) {
            StringBuilder sb = new StringBuilder();
            ArrayNode arr = (ArrayNode) content;
            for (JsonNode item : arr) {
                String type = item.path("type").asText();
                if ("text".equals(type)) {
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(item.path("text").asText(""));
                } else {
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(item.toString());
                }
            }
            if (result.path("isError").asBoolean(false)) {
                return "错误: " + sb;
            }
            return sb.toString();
        }
        return result.toString();
    }
}
