package com.timecontour.ai.internal;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.*;

@Configuration
public class Providers {
    @Profile("prod")
    @Configuration
    @EnableFeignClients(basePackages = "com.timecontour.ai.internal.provider.deepseek")
    static class DeepSeekConfig {
    }
}
