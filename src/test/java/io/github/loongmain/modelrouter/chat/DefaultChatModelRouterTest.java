package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties;
import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ModelConfig;
import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ProviderConfig;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultChatModelRouterTest {

    @BeforeEach
    void resetAgentScopeRegistry() {
        ModelRegistry.reset();
        RecordingModelProvider.reset();
    }

    @Test
    void usesFirstProviderAndCachesModelsByProviderAndAlias() {
        ChatModelRouterProperties properties = new ChatModelRouterProperties();
        properties.getProviders().put("alpha", provider("recording", "alpha-model"));
        properties.getProviders().put("beta", provider("recording", "beta-model"));
        ChatModelRouter router = newRouter(properties);

        assertEquals("alpha", router.currentProvider());
        assertEquals(java.util.Set.of("alpha", "beta"), router.providers());
        assertEquals(java.util.Set.of("chat"), router.modelKeys("alpha"));

        Model first = router.getModel();
        Model second = router.getModel("alpha", "chat");
        assertSame(first, second);
        assertEquals("alpha-model", first.getModelName());
        assertEquals(1, RecordingModelProvider.creations());

        router.switchProvider("beta");
        Model beta = router.getModel();
        assertEquals("beta", router.currentProvider());
        assertEquals("beta-model", beta.getModelName());
        assertEquals(2, RecordingModelProvider.creations());
    }

    @Test
    void resolvesProviderAndModelDefaults() {
        ChatModelRouterProperties properties = new ChatModelRouterProperties();
        ProviderConfig provider = provider("recording", "main-model");
        provider.setDefaultModel("chat");
        properties.getProviders().put("main", provider);
        ChatModelRouter router = newRouter(properties);

        assertEquals("chat", router.defaultModelKeyOf("main"));
        assertNotNull(router.getModel("main", "chat"));
    }

    @Test
    void rejectsUnknownProviderModelAndDefaultAlias() {
        ChatModelRouterProperties properties = new ChatModelRouterProperties();
        ProviderConfig provider = provider("recording", "main-model");
        provider.setDefaultModel("missing");
        properties.getProviders().put("main", provider);
        ChatModelRouter router = newRouter(properties);

        assertThrows(IllegalArgumentException.class, () -> router.getModel("unknown"));
        assertThrows(IllegalArgumentException.class, () -> router.getModel("main", "unknown"));
        assertThrows(IllegalArgumentException.class, () -> router.getModel("main"));
    }

    @Test
    void rejectsMissingModelNameAndInvalidDefaultProvider() {
        ChatModelRouterProperties properties = new ChatModelRouterProperties();
        ProviderConfig provider = provider("recording", null);
        properties.getProviders().put("main", provider);
        properties.setDefaultProvider("not-configured");

        IllegalArgumentException defaultProviderError =
                assertThrows(IllegalArgumentException.class, () -> newRouter(properties));
        assertTrue(defaultProviderError.getMessage().contains("default-provider"));

        properties.setDefaultProvider("main");
        ChatModelRouter router = newRouter(properties);
        IllegalArgumentException modelNameError =
                assertThrows(IllegalArgumentException.class, () -> router.getModel("main", "chat"));
        assertTrue(modelNameError.getMessage().contains("model-name"));
    }

    @Test
    void reportsMissingProviders() {
        ChatModelRouterProperties properties = new ChatModelRouterProperties();
        ChatModelRouter router = newRouter(properties);

        assertEquals(null, router.currentProvider());
        assertThrows(IllegalStateException.class, router::getModel);
    }

    private static ChatModelRouter newRouter(ChatModelRouterProperties properties) {
        ChatModelFactory factory = new ChatModelFactory(name -> {
            throw new IllegalStateException("no Spring bean: " + name);
        });
        return new DefaultChatModelRouter(properties, factory);
    }

    private static ProviderConfig provider(String protocol, String modelName) {
        ProviderConfig provider = new ProviderConfig();
        provider.setProtocol(protocol);
        provider.setApiKey("test-key");
        provider.setBaseUrl("https://example.test/v1");
        ModelConfig model = new ModelConfig();
        model.setModelName(modelName);
        provider.getModels().put("chat", model);
        return provider;
    }
}
