package com.chatbot.licita.configs.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.nio.file.Path;

@ConfigurationProperties(prefix = "ai.input-guard")
public record InputGuardProperties(

        String model,
        String revision,
        Path directory,
        double blockingRisk

) {

    public URI addressOf(String file) {
        return URI.create("https://huggingface.co/" + model + "/resolve/" + revision + "/" + file);
    }

    public Path pathOf(String file) {
        return directory.resolve(model)
                .resolve(revision)
                .resolve(file);
    }

}
