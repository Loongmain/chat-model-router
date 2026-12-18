package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties;
import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ComponentConfig;
import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ModelConfig;
import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ProviderConfig;
import io.agentscope.core.model.Model;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * {@link ChatModelRouter} 的默认实现。
 *
 * <p>模型按「厂商 key + 模型别名」缓存，同一配置只创建一次。配置对象在运行期应视为只读；
 * 启动后修改配置对象不会刷新缓存。需要切换模型时调用另一个厂商/别名，或重启后生效。
 */
class DefaultChatModelRouter implements ChatModelRouter {

    private static final Logger log = LoggerFactory.getLogger(DefaultChatModelRouter.class);

    private final ChatModelRouterProperties properties;
    private final ChatModelFactory factory;
    private final Map<ModelCacheKey, Model> cache = new ConcurrentHashMap<>();
    private final AtomicReference<String> activeProvider = new AtomicReference<>();

    DefaultChatModelRouter(ChatModelRouterProperties properties, ChatModelFactory factory) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.factory = Objects.requireNonNull(factory, "factory");

        String configuredDefault = trimToNull(properties.getDefaultProvider());
        if (configuredDefault != null) {
            if (!properties.getProviders().containsKey(configuredDefault)) {
                throw new IllegalArgumentException("loongmain.model-router.chat.default-provider 指向不存在的厂商: "
                        + configuredDefault + "，可选厂商: " + properties.getProviders().keySet());
            }
            this.activeProvider.set(configuredDefault);
        } else {
            this.activeProvider.set(properties.getProviders().keySet().stream()
                    .findFirst()
                    .orElse(null));
        }
    }

    @Override
    public Model getModel() {
        String provider = activeProvider.get();
        if (provider == null) {
            throw new IllegalStateException("没有配置任何 Chat 厂商，请检查 loongmain.model-router.chat.providers");
        }
        return getModel(provider);
    }

    @Override
    public Model getModel(String provider) {
        return getModel(provider, defaultModelKeyOf(provider));
    }

    @Override
    public Model getModel(String provider, String modelKey) {
        ProviderConfig providerConfig = providerConfig(provider);
        ModelConfig modelConfig = modelConfig(provider, modelKey);
        ResolvedChatModel resolved = resolve(provider, modelKey, providerConfig, modelConfig);

        ModelCacheKey cacheKey = new ModelCacheKey(provider, modelKey);
        return cache.computeIfAbsent(cacheKey, key -> factory.create(resolved));
    }

    @Override
    public Set<String> providers() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(properties.getProviders().keySet()));
    }

    @Override
    public Set<String> modelKeys(String provider) {
        ProviderConfig providerConfig = providerConfig(provider);
        return Collections.unmodifiableSet(new LinkedHashSet<>(providerConfig.getModels().keySet()));
    }

    @Override
    public String defaultModelKeyOf(String provider) {
        ProviderConfig providerConfig = providerConfig(provider);
        String configuredDefault = trimToNull(providerConfig.getDefaultModel());
        if (configuredDefault != null) {
            if (!providerConfig.getModels().containsKey(configuredDefault)) {
                throw new IllegalArgumentException("厂商 " + provider
                        + " 的 default-model 指向不存在的模型别名: " + configuredDefault
                        + "，可选模型: " + providerConfig.getModels().keySet());
            }
            return configuredDefault;
        }
        return providerConfig.getModels().keySet().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("厂商 " + provider + " 未配置任何模型"));
    }

    @Override
    public void switchProvider(String provider) {
        providerConfig(provider);
        activeProvider.set(provider);
        log.info("Switched active chat provider to {}", provider);
    }

    @Override
    public String currentProvider() {
        return activeProvider.get();
    }

    private ResolvedChatModel resolve(String provider,
                                      String modelKey,
                                      ProviderConfig providerConfig,
                                      ModelConfig modelConfig) {
        String modelName = trimToNull(modelConfig.getModelName());
        if (modelName == null) {
            throw new IllegalArgumentException("模型 " + provider + "/" + modelKey + " 未配置 model-name");
        }

        String providerProtocol = trimToNull(providerConfig.getProtocol());
        String modelProtocol = trimToNull(modelConfig.getProtocol());
        String protocol = firstNonBlank(modelProtocol, providerProtocol, trimToNull(provider));
        if (protocol == null) {
            throw new IllegalArgumentException("模型 " + provider + "/" + modelKey
                    + " 无法确定 protocol，请在厂商级或模型级配置 protocol");
        }

        return new ResolvedChatModel(
                provider,
                modelKey,
                protocol,
                providerConfig.getApiKey(),
                providerConfig.getBaseUrl(),
                modelName,
                firstNonBlank(modelConfig.getEndpointPath(), providerConfig.getEndpointPath(), null),
                modelConfig.getStream() != null ? modelConfig.getStream() : providerConfig.getStream(),
                modelConfig.getEnableThinking() != null
                        ? modelConfig.getEnableThinking()
                        : providerConfig.getEnableThinking(),
                mergeOptions(providerConfig.getOptions(), modelConfig.getOptions()),
                mergeComponents(providerConfig.getComponents(), modelConfig.getComponents()));
    }

    private ProviderConfig providerConfig(String provider) {
        ProviderConfig providerConfig = properties.getProviders().get(provider);
        if (providerConfig == null) {
            throw new IllegalArgumentException("未配置的 Chat 厂商: " + provider
                    + "，可选厂商: " + properties.getProviders().keySet());
        }
        return providerConfig;
    }

    private ModelConfig modelConfig(String provider, String modelKey) {
        ModelConfig modelConfig = providerConfig(provider).getModels().get(modelKey);
        if (modelConfig == null) {
            throw new IllegalArgumentException("厂商 " + provider + " 下无模型别名: " + modelKey
                    + "，可选模型: " + providerConfig(provider).getModels().keySet());
        }
        return modelConfig;
    }

    private static Map<String, Object> mergeOptions(Map<String, Object> providerOptions,
                                                    Map<String, Object> modelOptions) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (providerOptions != null) {
            merged.putAll(providerOptions);
        }
        if (modelOptions != null) {
            merged.putAll(modelOptions);
        }
        return ChatOptionNormalizer.normalize(merged);
    }

    private static List<ComponentConfig> mergeComponents(List<ComponentConfig> providerComponents,
                                                         List<ComponentConfig> modelComponents) {
        Map<String, ComponentConfig> merged = new LinkedHashMap<>();
        if (providerComponents != null) {
            for (ComponentConfig component : providerComponents) {
                if (component != null) {
                    merged.put(componentKey(component), component);
                }
            }
        }
        if (modelComponents != null) {
            for (ComponentConfig component : modelComponents) {
                if (component != null) {
                    merged.put(componentKey(component), component);
                }
            }
        }
        return List.copyOf(merged.values());
    }

    private static String componentKey(ComponentConfig component) {
        String type = trimToNull(component.getType());
        if (type == null) {
            return "type:" + component;
        }
        return type;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ModelCacheKey(String provider, String modelKey) {
    }
}
