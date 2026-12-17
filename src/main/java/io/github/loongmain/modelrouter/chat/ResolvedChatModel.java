package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ComponentConfig;

import java.util.List;
import java.util.Map;

/**
 * 厂商级与模型级配置合并后的最终模型参数。
 *
 * <p>该对象只在路由内部使用，API Key 不会出现在日志或异常信息中。
 */
record ResolvedChatModel(
        String provider,
        String modelKey,
        String protocol,
        String apiKey,
        String baseUrl,
        String modelName,
        String endpointPath,
        Boolean stream,
        Boolean enableThinking,
        Map<String, Object> options,
        List<ComponentConfig> components) {
}
