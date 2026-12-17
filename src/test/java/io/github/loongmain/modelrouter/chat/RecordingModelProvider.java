package io.github.loongmain.modelrouter.chat;

import io.agentscope.core.message.Msg;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelCreationContext;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.model.spi.ModelProvider;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 测试用 ModelProvider：支持 {@code recording:<model>}，记录创建 Model 时的上下文。
 */
public final class RecordingModelProvider implements ModelProvider {

    private static final String PREFIX = "recording:";
    private static final AtomicInteger CREATIONS = new AtomicInteger();
    private static final AtomicReference<Snapshot> LAST = new AtomicReference<>();

    static void reset() {
        CREATIONS.set(0);
        LAST.set(null);
    }

    static Snapshot last() {
        return LAST.get();
    }

    static int creations() {
        return CREATIONS.get();
    }

    @Override
    public String providerId() {
        return "recording";
    }

    @Override
    public boolean supports(String modelId) {
        return modelId != null && modelId.startsWith(PREFIX);
    }

    @Override
    public Model create(String modelId) {
        return create(modelId, ModelCreationContext.empty());
    }

    @Override
    public Model create(String modelId, ModelCreationContext context) {
        String modelName = modelId.substring(PREFIX.length());
        CREATIONS.incrementAndGet();
        LAST.set(new Snapshot(modelId, modelName, context));
        return new Model() {
            @Override
            public Flux<ChatResponse> stream(List<Msg> messages,
                                             List<ToolSchema> tools,
                                             GenerateOptions options) {
                return Flux.empty();
            }

            @Override
            public String getModelName() {
                return modelName;
            }
        };
    }

    record Snapshot(String modelId, String modelName, ModelCreationContext context) {
    }
}
