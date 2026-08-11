package org.example.maguabackground.dialogue;

import org.example.maguabackground.config.Setting;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

/**
 * @Author: yhl
 * @CreateTime: 2026-06-10  09:39
 * @Description: TODO
 */
@Component
public class DialogueManagement {
    @Autowired
    private Map<String, MessageContext> messageContextMap;
    @Autowired
    Setting setting;

    public String newDialogue() {
        String dialogueId= UUID.randomUUID().toString();
        messageContextMap.put(dialogueId, new MessageContext(Paths.get(setting.getDataDir(),dialogueId + ".jsonl")));
        return dialogueId;
    }
    public MessageContext getDialogue(String dialogueId) throws Exception {
        MessageContext messageContext = messageContextMap.get(dialogueId);
        if(messageContext!=null){
            return messageContext;
        }else{
            messageContext = new MessageContext(Paths.get(setting.getDataDir(),dialogueId + ".jsonl"));
            messageContext.loadFile();
            messageContextMap.put(dialogueId, messageContext);
            return messageContext;
        }
    }

    public boolean deleteDialogue(String dialogueId) throws Exception {
        messageContextMap.remove(dialogueId);
        return Files.deleteIfExists(Paths.get(setting.getDataDir(),dialogueId + ".jsonl"));
    }
}
