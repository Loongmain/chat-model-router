package io.github.loongmain.modelrouter.chat;

import io.agentscope.core.model.Model;

import java.util.Set;

/**
 * Chat 模型路由入口。
 *
 * <p>业务代码只依赖本接口，按「厂商 key + 模型别名」取得 AgentScope 的 {@link Model}。
 * 厂商、协议、Base URL、API Key、端点、预置参数和预置组件全部来自
 * {@code loongmain.model-router.chat.*} 配置，切换模型无需改业务代码。
 */
public interface ChatModelRouter {

    /**
     * 使用当前激活厂商的默认模型。
     *
     * @throws IllegalStateException 没有配置任何厂商时
     */
    Model getModel();

    /**
     * 使用指定厂商的默认模型。
     */
    Model getModel(String provider);

    /**
     * 使用指定厂商和模型别名对应的 Chat 模型。
     *
     * @param provider 厂商 key
     * @param modelKey 模型别名，即 {@code providers.<provider>.models} 下的 key
     */
    Model getModel(String provider, String modelKey);

    /**
     * 已配置的厂商 key。
     */
    Set<String> providers();

    /**
     * 指定厂商下已配置的模型别名。
     */
    Set<String> modelKeys(String provider);

    /**
     * 指定厂商的默认模型别名。
     */
    String defaultModelKeyOf(String provider);

    /**
     * 运行时切换当前激活厂商。
     */
    void switchProvider(String provider);

    /**
     * 当前激活厂商；未配置任何厂商时返回 {@code null}。
     */
    String currentProvider();
}
