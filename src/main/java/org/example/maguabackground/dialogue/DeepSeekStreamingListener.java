package org.example.maguabackground.dialogue;

import okhttp3.Response;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSourceListener;
import org.example.maguabackground.dialogue.entity.MessageVo;
import org.example.maguabackground.dialogue.entity.Usage;
import org.example.maguabackground.message.AssistantMessage;
import org.example.maguabackground.message.ToolMessage;
import org.example.maguabackground.tool.ToolCallAggregator;
import org.example.maguabackground.tool.ToolRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import reactor.core.publisher.Sinks;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * @Author: yhl
 * @CreateTime: 2026-06-09  14:56
 * @Description: TODO
 */
public class DeepSeekStreamingListener extends EventSourceListener {
    private MessageContext messageContext;
    private Sinks.Many<MessageVo> out;
    private Runnable streamOneRound;
    private JsonMapper jsonMapper = JsonMapper.builder().build();
    private StringBuilder reasoningSb = new StringBuilder();
    private StringBuilder contentSb = new StringBuilder();
    private ToolCallAggregator toolCall;
    /** 主动取消标志：避免 onFailure 把“主动取消”误当成致命错误广播出去 */
    private volatile boolean cancelled = false;

    public DeepSeekStreamingListener(Sinks.Many<MessageVo> out, MessageContext messageContext, ToolRegistry toolRegistry, Runnable streamOneRound) {
        this.out = out;
        this.messageContext = messageContext;
        this.streamOneRound = streamOneRound;
        this.toolCall = new ToolCallAggregator(toolRegistry);
    }

    @Override
    public void onOpen(@NotNull EventSource eventSource, @NotNull Response response) {
        System.out.println("SSE 连接已建立");
    }

    @Override
    public void onEvent(@NotNull EventSource eventSource, @Nullable String id, @Nullable String type, @NotNull String data) {
        try{
            if ("[DONE]".equals(data)) {
                if(toolCall.hasTools()){
                    messageContext.addMessage(new AssistantMessage(toolCall.toToolCallsJson(),reasoningSb.toString(),contentSb.toString()));
                    List<ToolMessage> toolMessages = toolCall.executeAll(out);
                    for (ToolMessage toolMessage : toolMessages) {
                        messageContext.addMessage(toolMessage);
                    }
                    cancelled = true;
                    eventSource.cancel();
                    out.tryEmitNext(new MessageVo("done", "工具调用完毕。"));
                    streamOneRound.run();
                }else{
                    messageContext.addMessage(new AssistantMessage(contentSb.toString()));
                    out.tryEmitNext(new MessageVo("done", "最终回答完毕。"));
                    out.tryEmitComplete();
                }
                return;
            }

            JsonNode root = jsonMapper.readTree(data);
            JsonNode delta = root.path("choices").path(0).path("delta");
            JsonNode reasoningContent = delta.path("reasoning_content");
            if (!reasoningContent.isMissingNode() && !reasoningContent.isNull() && !reasoningContent.asText().isEmpty()) {
                String reasoning =reasoningContent.asText();
                reasoningSb.append(reasoning);
                out.tryEmitNext(new MessageVo("reasoning",reasoning ));
            }
            JsonNode content = delta.path("content");
            if (!content.isMissingNode() && !content.isNull() && !content.asText().isEmpty()) {
                String  contentStr=content.asText();
                contentSb.append(contentStr);
                out.tryEmitNext(new MessageVo("content", contentStr));
            }
            JsonNode toolCalls = delta.path("tool_calls");
            if (!toolCalls.isMissingNode() && !toolCalls.isNull() ) {
                for (JsonNode tc : toolCalls) {
                    toolCall.add(tc);
                }
            }

            JsonNode usage = root.path("usage");
            if (!usage.isMissingNode() && !usage.isNull() && !usage.isEmpty()) {
                System.out.println("[usage-raw] " + usage);
                Usage usageData = jsonMapper.treeToValue(usage, Usage.class);
                out.tryEmitNext(new MessageVo("usage", usageData));
            }
        }catch (Exception e){
            e.printStackTrace();
            cancelled = true;
            eventSource.cancel();
            out.tryEmitNext(new MessageVo("done", "回答异常终止！"));
            out.tryEmitComplete();
        }
    }

    @Override
    public void onClosed(@NotNull EventSource eventSource) {
        System.out.println("SSE 连接已正常关闭");
    }

    @Override
    public void onFailure(@NotNull EventSource eventSource, @Nullable Throwable t, @Nullable Response response) {
        if (cancelled) {
            // 是我们主动 cancel 触发的 onFailure，静默收尾，不当作错误
            return;
        }
        System.err.println("发生错误！");
        t.printStackTrace();
        out.tryEmitError(t);
    }

}
