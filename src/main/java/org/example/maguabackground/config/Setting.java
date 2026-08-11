package org.example.maguabackground.config;

import lombok.Data;
import org.example.maguabackground.util.AppHome;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * agent 相关配置，对应 application.yaml 中 agent.setting.*
 */
@Component
@Data
public class Setting {
    @Value("${agent.setting.apiKey}")
    private String apiKey;
    @Value("${agent.setting.apiUrl}")
    private String apiUrl;
    @Value("${agent.setting.model}")
    private String model;


    private String projectPath;
    private String dataDir= String.valueOf(AppHome.resolve().resolve("data/dialogues"));
    private boolean stream=true;
    private boolean streamOptions=true;
    private String thinking="enabled";
    private String reasoningEffort="high";
    private Integer temperature;
    private Integer topP;
    private String toolChoice;


}
