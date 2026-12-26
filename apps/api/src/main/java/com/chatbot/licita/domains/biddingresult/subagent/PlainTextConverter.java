package com.chatbot.licita.domains.biddingresult.subagent;

import org.springframework.ai.tool.execution.ToolCallResultConverter;

import java.lang.reflect.Type;

public class PlainTextConverter implements ToolCallResultConverter {

    @Override
    public String convert(Object result, Type returnType) {
        return result.toString();
    }

}
