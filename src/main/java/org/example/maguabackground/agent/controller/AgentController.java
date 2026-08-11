package org.example.maguabackground.agent.controller;

import org.example.maguabackground.agent.entity.AskDto;
import org.example.maguabackground.dialogue.DialogueService;
import org.example.maguabackground.dialogue.DialogueManagement;
import org.example.maguabackground.dialogue.entity.MessageVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * @Author: yhl
 * @CreateTime: 2026-06-12  10:00
 * @Description: TODO
 */
@RestController
public class AgentController {
    @Autowired
    DialogueManagement management;
    @Autowired
    DialogueService dialogueService;
    @PostMapping(value = "/newDialogue")
    public String newDialogue() {
        return management.newDialogue();
    }
    @PostMapping(value = "/deleteDialogue")
    public boolean deleteDialogue(@RequestBody AskDto askDto) throws Exception {
        return management.deleteDialogue(askDto.getDialogueId());
    }
    @PostMapping(value = "/streamAsk", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<MessageVo> streamAsk(@RequestBody AskDto askDto) {
        return dialogueService.streamAsk(askDto.getDialogueId(),askDto.getQuestion());
    }
}
