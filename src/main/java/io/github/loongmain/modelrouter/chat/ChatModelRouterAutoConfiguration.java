package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

/**
 * Chat 模型路由自动配置。
 *
 * <p>只注册 {@link ChatModelRouter}。模型本身按需创建并缓存，不在应用启动时创建，也不会
 * 注册额外的 {@link Model} Bean，避免与 AgentScope 官方 Provider Starter 的自动配置冲突。
 */
@AutoConfiguration
@ConditionalOnClass({Model.class, ModelRegistry.class})
@EnableConfigurationProperties(ChatModelRouterProperties.class)
public class ChatModelRouterAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ChatModelRouter chatModelRouter(ChatModelRouterProperties properties,
                                           ApplicationContext applicationContext) {
        ChatModelFactory factory = new ChatModelFactory(applicationContext::getBean);
        return new DefaultChatModelRouter(properties, factory);
    }
}
