package io.github.loongmain.modelrouter.chat.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chat 模型路由配置。
 *
 * <p>配置结构：
 * <pre>
 * model-router:
 *   chat:
 *     default-provider: deepseek
 *     providers:
 *       deepseek:
 *         protocol: deepseek
 *         api-key: ...
 *         base-url: https://api.deepseek.com
 *         default-model: chat
 *         options:
 *           contextWindowSize: 65536
 *         components:
 *           - type: io.agentscope.core.model.GenerateOptions
 *             properties:
 *               temperature: 0.7
 *         models:
 *           chat:
 *             model-name: deepseek-chat
 *             endpoint-path: /chat/completions
 * </pre>
 *
 * <p>厂商级配置为默认值，模型级配置可以覆盖：{@code protocol}、{@code endpoint-path}、
 * {@code stream}、{@code enable-thinking}、{@code options} 和 {@code components}。
 * {@code options} 按 key 合并，模型级优先；{@code components} 按组件类型合并，模型级优先。
 * {@code base-url} 与 {@code api-key} 是厂商级配置，同一厂商的模型共享。
 */
@ConfigurationProperties(prefix = "loongmain.model-router.chat", ignoreUnknownFields = false)
public class ChatModelRouterProperties {

    /**
     * 默认厂商 key；为空时使用 providers 中的第一个厂商。
     */
    private String defaultProvider;

    /**
     * 厂商表：key 为业务侧使用的厂商标识，例如 deepseek、openai、relay。
     */
    private Map<String, ProviderConfig> providers = new LinkedHashMap<>();

    public String getDefaultProvider() {
        return defaultProvider;
    }

    public void setDefaultProvider(String defaultProvider) {
        this.defaultProvider = defaultProvider;
    }

    public Map<String, ProviderConfig> getProviders() {
        return providers;
    }

    public void setProviders(Map<String, ProviderConfig> providers) {
        this.providers = providers == null ? new LinkedHashMap<>() : providers;
    }

    /**
     * 一个厂商的连接配置和模型列表。
     */
    public static class ProviderConfig {

        /**
         * 底层 AgentScope Provider 协议，例如 openai、dashscope、deepseek、glm、kimi、minimax、
         * gemini、anthropic、ollama。为空时使用厂商 key 本身作为协议。
         *
         * <p>OpenAI 兼容的中转厂商应显式配置 {@code protocol: openai}。
         */
        private String protocol;

        /**
         * 服务端 Base URL；为空时由 AgentScope 对应 Provider 使用其默认值。
         */
        private String baseUrl;

        /**
         * API Key；为空时由 AgentScope 对应 Provider 尝试读取环境变量。
         */
        private String apiKey;

        /**
         * 该厂商下所有模型默认使用的端点路径，模型级 endpoint-path 可覆盖。
         */
        private String endpointPath;

        /**
         * 是否默认使用流式调用；为空时由 AgentScope 使用其默认值。
         */
        private Boolean stream;

        /**
         * 是否开启思考/推理模式；为空时由 AgentScope 使用其默认值。
         */
        private Boolean enableThinking;

        /**
         * 传给 ModelCreationContext.options 的厂商级预置参数。
         */
        private Map<String, Object> options = new LinkedHashMap<>();

        /**
         * 传给 ModelCreationContext.components 的厂商级预置组件。
         */
        private List<ComponentConfig> components = new ArrayList<>();

        /**
         * 该厂商默认使用的模型别名（models 的 key）；为空时使用第一个模型。
         */
        private String defaultModel;

        /**
         * 模型表：key 为业务侧使用的模型别名，例如 chat、reasoner、fast。
         */
        private Map<String, ModelConfig> models = new LinkedHashMap<>();

        public String getProtocol() {
            return protocol;
        }

        public void setProtocol(String protocol) {
            this.protocol = protocol;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getEndpointPath() {
            return endpointPath;
        }

        public void setEndpointPath(String endpointPath) {
            this.endpointPath = endpointPath;
        }

        public Boolean getStream() {
            return stream;
        }

        public void setStream(Boolean stream) {
            this.stream = stream;
        }

        public Boolean getEnableThinking() {
            return enableThinking;
        }

        public void setEnableThinking(Boolean enableThinking) {
            this.enableThinking = enableThinking;
        }

        public Map<String, Object> getOptions() {
            return options;
        }

        public void setOptions(Map<String, Object> options) {
            this.options = options == null ? new LinkedHashMap<>() : options;
        }

        public List<ComponentConfig> getComponents() {
            return components;
        }

        public void setComponents(List<ComponentConfig> components) {
            this.components = components == null ? new ArrayList<>() : components;
        }

        public String getDefaultModel() {
            return defaultModel;
        }

        public void setDefaultModel(String defaultModel) {
            this.defaultModel = defaultModel;
        }

        public Map<String, ModelConfig> getModels() {
            return models;
        }

        public void setModels(Map<String, ModelConfig> models) {
            this.models = models == null ? new LinkedHashMap<>() : models;
        }
    }

    /**
     * 单个 Chat 模型配置。
     */
    public static class ModelConfig {

        /**
         * 服务端真实模型名，例如 deepseek-chat、gpt-4o、qwen-plus。
         */
        private String modelName;

        /**
         * 模型级协议覆盖；为空时使用厂商级 protocol。
         */
        private String protocol;

        /**
         * 模型级端点路径覆盖；为空时使用厂商级 endpoint-path。
         */
        private String endpointPath;

        /**
         * 模型级流式覆盖；为空时使用厂商级 stream。
         */
        private Boolean stream;

        /**
         * 模型级思考模式覆盖；为空时使用厂商级 enable-thinking。
         */
        private Boolean enableThinking;

        /**
         * 模型级 options（预置参数），与厂商级 options 按 key 合并，模型级优先。
         */
        private Map<String, Object> options = new LinkedHashMap<>();

        /**
         * 模型级 components（预置组件），与厂商级 components 按类型合并，模型级优先。
         */
        private List<ComponentConfig> components = new ArrayList<>();

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public String getProtocol() {
            return protocol;
        }

        public void setProtocol(String protocol) {
            this.protocol = protocol;
        }

        public String getEndpointPath() {
            return endpointPath;
        }

        public void setEndpointPath(String endpointPath) {
            this.endpointPath = endpointPath;
        }

        public Boolean getStream() {
            return stream;
        }

        public void setStream(Boolean stream) {
            this.stream = stream;
        }

        public Boolean getEnableThinking() {
            return enableThinking;
        }

        public void setEnableThinking(Boolean enableThinking) {
            this.enableThinking = enableThinking;
        }

        public Map<String, Object> getOptions() {
            return options;
        }

        public void setOptions(Map<String, Object> options) {
            this.options = options == null ? new LinkedHashMap<>() : options;
        }

        public List<ComponentConfig> getComponents() {
            return components;
        }

        public void setComponents(List<ComponentConfig> components) {
            this.components = components == null ? new ArrayList<>() : components;
        }
    }

    /**
     * 一个预置组件的声明。
     *
     * <p>组件来源二选一：
     * <ul>
     *   <li>{@code bean}：引用 Spring 容器中的 Bean，通过 {@code type} 注册到
     *       {@code ModelCreationContext.components}；</li>
     *   <li>{@code properties}：由 Starter 根据 {@code type} 的 {@code builder()} /
     *       无参构造创建对象，再将属性绑定到对象或 builder 上。</li>
     * </ul>
     *
     * <p>{@code type} 使用组件在 AgentScope 中消费时的类型，通常是接口或具体类。例如
     * {@code io.agentscope.core.model.GenerateOptions}、
     * {@code io.agentscope.core.model.transport.ProxyConfig}、
     * {@code io.agentscope.core.model.transport.HttpTransport}。
     */
    public static class ComponentConfig {

        /**
         * 组件类型全限定名。
         */
        private String type;

        /**
         * Spring Bean 名称；与 properties 二选一。
         */
        private String bean;

        /**
         * 组件属性；组件 type 需要具备 public builder() 或可绑定构造器。
         * 属性 key 使用 builder 方法名或 JavaBean 属性名，支持 kebab-case。
         */
        private Map<String, Object> properties = new LinkedHashMap<>();

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getBean() {
            return bean;
        }

        public void setBean(String bean) {
            this.bean = bean;
        }

        public Map<String, Object> getProperties() {
            return properties;
        }

        public void setProperties(Map<String, Object> properties) {
            this.properties = properties == null ? new LinkedHashMap<>() : properties;
        }
    }
}
