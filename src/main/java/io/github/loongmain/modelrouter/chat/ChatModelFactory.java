package io.github.loongmain.modelrouter.chat;

import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelCreationContext;
import io.agentscope.core.model.ModelRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.function.Function;

/**
 * 根据合并后的配置创建 AgentScope {@link Model}。
 *
 * <p>只通过公开的 {@link ModelRegistry} / ModelProvider SPI 创建模型，不直接依赖某个厂商的
 * 模型实现类。{@code protocol} 决定使用哪个 Provider，例如：
 * <pre>
 * provider=relay, protocol=openai, modelName=openai/gpt-4o
 *   -> modelId = "openai:openai/gpt-4o"
 *   -> OpenAIModelProvider 使用 relay 自己的 base-url 和 api-key
 * </pre>
 */
final class ChatModelFactory {

    private static final Logger log = LoggerFactory.getLogger(ChatModelFactory.class);

    private final ModelComponentFactory componentFactory;

    ChatModelFactory(Function<String, Object> beanResolver) {
        this.componentFactory = new ModelComponentFactory(beanResolver);
    }

    Model create(ResolvedChatModel model) {
        ModelCreationContext.Builder context = ModelCreationContext.builder()
                .apiKey(model.apiKey())
                .baseUrl(model.baseUrl())
                .endpointPath(model.endpointPath())
                .stream(model.stream())
                .enableThinking(model.enableThinking());

        if (model.options() != null) {
            model.options().forEach(context::option);
        }

        Map<Class<?>, Object> components;
        try {
            components = componentFactory.resolveComponents(model.components());
        } catch (RuntimeException ex) {
            throw new IllegalStateException("Chat 模型 " + model.provider() + "/" + model.modelKey()
                    + " 的 components 配置无效: " + ex.getMessage(), ex);
        }
        components.forEach((type, value) -> addComponent(context, type, value));

        String modelId = model.protocol() + ":" + model.modelName();
        log.info("Creating chat model {}/{} -> protocol={}, model={}, endpoint={}, baseUrl={}, "
                        + "options={}, components={}",
                model.provider(), model.modelKey(), model.protocol(), model.modelName(),
                model.endpointPath(), model.baseUrl(), model.options().keySet(),
                components.keySet().stream().map(Class::getName).toList());
        try {
            return ModelRegistry.resolve(modelId, context.build());
        } catch (RuntimeException ex) {
            throw new IllegalStateException("无法创建 Chat 模型 " + model.provider() + "/"
                    + model.modelKey() + " (protocol=" + model.protocol() + ", model="
                    + model.modelName() + ")。请检查对应 AgentScope Provider 扩展是否在 classpath、"
                    + "base-url/api-key 和组件配置: " + ex.getMessage(), ex);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addComponent(ModelCreationContext.Builder context,
                                     Class<?> type,
                                     Object value) {
        context.component((Class) type, value);
    }
}
