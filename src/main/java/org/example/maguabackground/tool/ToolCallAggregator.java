package org.example.maguabackground.tool;

import org.example.maguabackground.dialogue.entity.MessageVo;
import org.example.maguabackground.message.ToolMessage;
import reactor.core.publisher.Sinks;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @Author: yhl
 * @CreateTime: 2026-07-08  16:17
 * @Description: TODO
 */

public class ToolCallAggregator {
    private class Part {
        String id = "";
        String name = "";
        StringBuilder arguments = new StringBuilder();
    }
    private ToolRegistry registry;
    private Map<Integer, Part> parts = new HashMap<>();
    private JsonMapper jsonMapper = JsonMapper.builder().build();

    public ToolCallAggregator(ToolRegistry registry) {
        this.registry = registry;
    }


    public boolean hasTools(){
        return !parts.isEmpty();
    }
    public void add(JsonNode toolCalls){
        int index = toolCalls.path("index").asInt(0);
        Part part = parts.computeIfAbsent(index, k -> new Part());
        if (toolCalls.has("id") && !toolCalls.get("id").isNull()) {
            part.id = toolCalls.get("id").asText();
        }
        JsonNode fn = toolCalls.path("function");
        if (fn.has("name") && !fn.get("name").isNull()) {
            part.name = fn.get("name").asText();
        }
        if (fn.has("arguments") && !fn.get("arguments").isNull()) {
            part.arguments.append(fn.get("arguments").asText());
        }
    }
    public JsonNode toToolCallsJson() {

        ArrayNode array = jsonMapper.createArrayNode();
        for (Part part : parts.values()) {
            ObjectNode toolCall = jsonMapper.createObjectNode();
            toolCall.put("id", part.id);
            toolCall.put("type", "function");
            ObjectNode function = jsonMapper.createObjectNode();
            function.put("name", part.name);
            function.put("arguments", part.arguments.toString());
            toolCall.set("function", function);
            array.add(toolCall);
        }
        return array;
    }
    public List<ToolMessage> executeAll(Sinks.Many<MessageVo> out) {
        List<ToolMessage> results = new ArrayList<>();
        for (Part part : parts.values()) {
            try {
                JsonNode args = jsonMapper.readTree(part.arguments.toString());

                out.tryEmitNext(new MessageVo("tool_start", part.name));
                String result = registry.execute(part.name, args);
                out.tryEmitNext(new MessageVo("tool_result",  part.name));

                results.add(new ToolMessage(part.id, result));
            } catch (Exception e) {
                String err = "工具调用出错: " + e.getMessage();
                out.tryEmitNext(new MessageVo("tool_error", part.name));
                results.add(new ToolMessage(part.id, err));
            }
        }
        return results;
    }

}
