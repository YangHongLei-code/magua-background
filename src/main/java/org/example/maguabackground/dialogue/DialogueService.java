package org.example.maguabackground.dialogue;

import okhttp3.*;
import okhttp3.sse.EventSource;
import okhttp3.sse.EventSources;
import org.example.maguabackground.dialogue.entity.MessageVo;
import org.example.maguabackground.message.UserMessage;
import org.springframework.stereotype.Component;
import org.example.maguabackground.config.Setting;
import org.example.maguabackground.tool.ToolRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;



@Component
public class DialogueService {
    @Autowired
    DialogueManagement dialogueManagement;
    @Autowired
    private OkHttpClient okHttpClient;
    @Autowired
    private Setting setting;
    @Autowired
    private ToolRegistry toolRegistry;

    private JsonMapper jsonMapper = JsonMapper.builder().build();;
    private Request buildRequest(MessageContext messageContext) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", setting.getModel());
        body.put("messages", messageContext.getMessages());
        body.put("tools", toolRegistry.allToolSchemas());
        body.put("thinking", Map.of("type", setting.getThinking()));
        body.put("stream", setting.isStream());
        body.put("stream_options", Map.of("include_usage", true));
        body.put("reasoning_effort", setting.getReasoningEffort());
        RequestBody requestBody = RequestBody.create(jsonMapper.writeValueAsString(body), MediaType.parse("application/json; charset=utf-8"));
        Request request = new Request.Builder()
                .url(setting.getApiUrl())
                .post(requestBody)
                .header("Authorization", "Bearer " + setting.getApiKey())
                .header("Accept", "text/event-stream")
                .build();
        return request;
    }



    public Flux<MessageVo> streamAsk(String dialogueId, String userMessage) {
        Sinks.Many<MessageVo> out = Sinks.many().unicast().onBackpressureBuffer();
        return out.asFlux().doOnSubscribe(sub -> Schedulers.boundedElastic().schedule(() -> {
            try {

                MessageContext messageContext=dialogueManagement.getDialogue(dialogueId);
                messageContext.addMessage(new UserMessage(userMessage));
                streamOneRound(messageContext, out);

            } catch (Exception e) {
                out.tryEmitError(e);
            }
        }));
    }
    private void streamOneRound(MessageContext messageContext, Sinks.Many<MessageVo> out) {
        EventSource.Factory factory = EventSources.createFactory(okHttpClient);
        DeepSeekStreamingListener listener = new DeepSeekStreamingListener(out, messageContext, toolRegistry, () -> streamOneRound(messageContext, out));
        factory.newEventSource(buildRequest(messageContext), listener);
    }




}
