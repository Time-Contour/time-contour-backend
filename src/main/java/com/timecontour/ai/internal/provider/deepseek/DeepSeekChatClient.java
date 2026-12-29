package com.timecontour.ai.internal.provider.deepseek;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(
    name = "deepseek",
    url = "${app.ai.deepseek.base-url:https://api.deepseek.com}"
)
public interface DeepSeekChatClient {

    /**
     * Sends a chat completion request to the configured DeepSeek endpoint.
     */
    @PostMapping(
        value = "/chat/completions",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    DeepSeekChatResponse createChatCompletion(
        @RequestHeader("Authorization") String authorization,
        @RequestBody DeepSeekChatRequest request
    );
}
