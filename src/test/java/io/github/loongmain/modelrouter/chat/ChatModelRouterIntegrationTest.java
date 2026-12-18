package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelCreationContext;
import io.agentscope.core.model.ModelRegistry;
import io.agentscope.core.model.transport.ProxyConfig;
import io.agentscope.core.model.transport.ProxyType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatModelRouterIntegrationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ChatModelRouterAutoConfiguration.class, TestBeans.class);

    @BeforeEach
    void resetState() {
        ModelRegistry.reset();
        RecordingModelProvider.reset();
    }

    @Test
    void bindsConfigurationAndAppliesInheritanceAndOverrides() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.default-provider=relay",
                        "loongmain.model-router.chat.providers.relay.protocol=recording",
                        "loongmain.model-router.chat.providers.relay.api-key=relay-key",
                        "loongmain.model-router.chat.providers.relay.base-url=https://relay.example.test/v1",
                        "loongmain.model-router.chat.providers.relay.endpoint-path=/provider/chat",
                        "loongmain.model-router.chat.providers.relay.stream=true",
                        "loongmain.model-router.chat.providers.relay.enable-thinking=true",
                        "loongmain.model-router.chat.providers.relay.options.contextWindowSize=128000",
                        "loongmain.model-router.chat.providers.relay.options.shared=provider",
                        "loongmain.model-router.chat.providers.relay.components[0].type="
                                + "io.agentscope.core.model.GenerateOptions",
                        "loongmain.model-router.chat.providers.relay.components[0].properties.temperature=0.2",
                        "loongmain.model-router.chat.providers.relay.components[0].properties.maxTokens=1024",
                        "loongmain.model-router.chat.providers.relay.components[1].type="
                                + "io.github.loongmain.modelrouter.chat.TestComponent",
                        "loongmain.model-router.chat.providers.relay.components[1].bean=testComponent",
                        "loongmain.model-router.chat.providers.relay.components[2].type="
                                + "io.agentscope.core.model.transport.ProxyConfig",
                        "loongmain.model-router.chat.providers.relay.components[2].properties.type=HTTP",
                        "loongmain.model-router.chat.providers.relay.components[2].properties.host=proxy.example.test",
                        "loongmain.model-router.chat.providers.relay.components[2].properties.port=8080",
                        "loongmain.model-router.chat.providers.relay.default-model=chat",
                        "loongmain.model-router.chat.providers.relay.models.chat.model-name=relay-chat",
                        "loongmain.model-router.chat.providers.relay.models.chat.endpoint-path=/model/chat",
                        "loongmain.model-router.chat.providers.relay.models.chat.stream=false",
                        "loongmain.model-router.chat.providers.relay.models.chat.options.shared=model",
                        "loongmain.model-router.chat.providers.relay.models.chat.options.nativeStructuredOutput=false",
                        "loongmain.model-router.chat.providers.relay.models.chat.components[0].type="
                                + "io.agentscope.core.model.GenerateOptions",
                        "loongmain.model-router.chat.providers.relay.models.chat.components[0].properties.temperature=0.7",
                        "loongmain.model-router.chat.providers.relay.models.chat.components[0].properties.maxTokens=2048",
                        "loongmain.model-router.chat.providers.relay.models.chat.components[0]"
                                + ".properties.reasoningEffort=high",
                        "loongmain.model-router.chat.providers.backup.protocol=recording",
                        "loongmain.model-router.chat.providers.backup.api-key=backup-key",
                        "loongmain.model-router.chat.providers.backup.default-model=fast",
                        "loongmain.model-router.chat.providers.backup.models.fast.model-name=backup-fast")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ChatModelRouter router = context.getBean(ChatModelRouter.class);
                    assertEquals("relay", router.currentProvider());
                    assertEquals(java.util.Set.of("relay", "backup"), router.providers());

                    Model first = router.getModel();
                    Model second = router.getModel("relay", "chat");
                    assertSame(first, second);
                    assertEquals("relay-chat", first.getModelName());
                    assertEquals(1, RecordingModelProvider.creations());

                    RecordingModelProvider.Snapshot snapshot = RecordingModelProvider.last();
                    assertNotNull(snapshot);
                    assertEquals("recording:relay-chat", snapshot.modelId());
                    ModelCreationContext modelContext = snapshot.context();
                    assertEquals("relay-key", modelContext.getApiKey());
                    assertEquals("https://relay.example.test/v1", modelContext.getBaseUrl());
                    assertEquals("/model/chat", modelContext.getEndpointPath());
                    assertFalse(modelContext.getStream());
                    assertTrue(modelContext.getEnableThinking());

                    Map<String, Object> options = modelContext.getOptions();
                    assertEquals(128000, options.get("contextWindowSize"));
                    assertEquals("model", options.get("shared"));
                    assertEquals(Boolean.FALSE, options.get("nativeStructuredOutput"));

                    GenerateOptions generateOptions = modelContext.component(GenerateOptions.class);
                    assertNotNull(generateOptions);
                    assertEquals(0.7, generateOptions.getTemperature());
                    assertEquals(2048, generateOptions.getMaxTokens());
                    assertEquals("high", generateOptions.getReasoningEffort());

                    TestComponent beanComponent = modelContext.component(TestComponent.class);
                    assertNotNull(beanComponent);
                    assertEquals("spring-bean", beanComponent.getSource());

                    ProxyConfig proxyConfig = modelContext.component(ProxyConfig.class);
                    assertNotNull(proxyConfig);
                    assertEquals(ProxyType.HTTP, proxyConfig.getType());
                    assertEquals("proxy.example.test", proxyConfig.getHost());
                    assertEquals(8080, proxyConfig.getPort());

                    router.switchProvider("backup");
                    Model backup = router.getModel();
                    assertEquals("backup", router.currentProvider());
                    assertEquals("backup-fast", backup.getModelName());
                    assertEquals(2, RecordingModelProvider.creations());
                });
    }

    @Test
    void createsModelsThroughRealAgentScopeProviderExtensions() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.default-provider=deepseek",
                        "loongmain.model-router.chat.providers.deepseek.protocol=deepseek",
                        "loongmain.model-router.chat.providers.deepseek.api-key=test-key",
                        "loongmain.model-router.chat.providers.deepseek.default-model=chat",
                        "loongmain.model-router.chat.providers.deepseek.models.chat.model-name=deepseek-chat",
                        "loongmain.model-router.chat.providers.openai.protocol=openai",
                        "loongmain.model-router.chat.providers.openai.api-key=test-key",
                        "loongmain.model-router.chat.providers.openai.base-url=https://api.openai.test/v1",
                        "loongmain.model-router.chat.providers.openai.models.smart.model-name=gpt-4o")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ChatModelRouter router = context.getBean(ChatModelRouter.class);

                    assertEquals("deepseek-chat", router.getModel().getModelName());
                    assertEquals("gpt-4o", router.getModel("openai").getModelName());
                    assertThrows(IllegalArgumentException.class,
                            () -> router.getModel("not-configured"));
                });
    }

    @Test
    void failsFastWhenDefaultProviderDoesNotExist() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.default-provider=missing",
                        "loongmain.model-router.chat.providers.relay.protocol=recording")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    @Test
    void rejectsUnknownConfigurationProperty() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.providers.relay.protocol=recording",
                        "loongmain.model-router.chat.providers.relay.unknown-option=value")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    @Test
    void reportsComponentBindingErrorsWhenModelIsFirstUsed() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.default-provider=relay",
                        "loongmain.model-router.chat.providers.relay.protocol=recording",
                        "loongmain.model-router.chat.providers.relay.api-key=relay-key",
                        "loongmain.model-router.chat.providers.relay.components[0].type="
                                + "io.agentscope.core.model.GenerateOptions",
                        "loongmain.model-router.chat.providers.relay.components[0].properties.noSuchProperty=1",
                        "loongmain.model-router.chat.providers.relay.models.chat.model-name=relay-chat")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ChatModelRouter router = context.getBean(ChatModelRouter.class);
                    IllegalStateException error =
                            assertThrows(IllegalStateException.class, () -> router.getModel("relay", "chat"));
                    assertTrue(error.getMessage().contains("components"));
                    assertTrue(error.getMessage().contains("noSuchProperty"));
                });
    }

    @Test
    void configurationPropertiesExposeMultipleProviders() {
        contextRunner
                .withPropertyValues(
                        "loongmain.model-router.chat.providers.relay.protocol=openai",
                        "loongmain.model-router.chat.providers.relay.api-key=relay-key",
                        "loongmain.model-router.chat.providers.relay.models.smart.model-name=openai/gpt-4o",
                        "loongmain.model-router.chat.providers.relay.models.smart.endpoint-path=/chat/completions")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ChatModelRouterProperties properties =
                            context.getBean(ChatModelRouterProperties.class);
                    assertEquals("relay", properties.getProviders().keySet().iterator().next());
                    assertEquals("openai/gpt-4o", properties.getProviders().get("relay")
                            .getModels().get("smart").getModelName());
                    assertFalse(context.getBean(ChatModelRouter.class).providers().isEmpty());
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class TestBeans {

        @Bean
        TestComponent testComponent() {
            return new TestComponent("spring-bean");
        }
    }
}
