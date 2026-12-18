# chat-model-router

基于 **Spring Boot 4.2.0** 与 **AgentScope Java 2.0.5** 的 Chat 模型 Starter。
通过 `loongmain.model-router.chat.*` 配置多个厂商、多个模型，业务代码只依赖
`ChatModelRouter`，按「厂商 key + 模型别名」获取 AgentScope `Model`。

本项目的版本由父项目 `agent-starter-parent` 管理：
Spring Boot 4.2.0、AgentScope 2.0.5，以及 `chat-model-router` 自身的发版版本。
父项目和本项目是两个独立项目，父项目不是本项目的聚合工程。
Java 包名为 `io.github.loongmain.modelrouter.chat`。
当前版本为 `0.1.0-SNAPSHOT`，先发布到 Central Portal snapshot 仓库验证，通过后再发布 `0.1.0`。

## 依赖

```xml
<repositories>
    <repository>
        <id>central-portal-snapshots</id>
        <name>Central Portal Snapshots</name>
        <url>https://central.sonatype.com/repository/maven-snapshots/</url>
        <releases>
            <enabled>false</enabled>
        </releases>
        <snapshots>
            <enabled>true</enabled>
        </snapshots>
    </repository>
</repositories>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>io.github.loongmain</groupId>
            <artifactId>agent-starter-parent</artifactId>
            <version>0.1.0-SNAPSHOT</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependency>
    <groupId>io.github.loongmain</groupId>
    <artifactId>chat-model-router</artifactId>
</dependency>
```

也可以直接写 `chat-model-router` 的版本，或在本项目开发时作为 Maven parent 继承父 POM。
引入依赖后 Spring Boot 自动配置生效，不需要额外的 `@Enable*` 注解。
`0.1.0-SNAPSHOT` 必须配置上面的 snapshot 仓库才能解析；正式发布后去掉该仓库并将版本改为 `0.1.0`。

Starter 自带以下 AgentScope Provider 扩展：

| protocol | 说明 |
| --- | --- |
| `openai` | OpenAI 及任意 OpenAI 兼容协议；也可用于中转厂商 |
| `deepseek` / `glm` / `kimi` / `minimax` | 由 `agentscope-extensions-model-openai` 提供的兼容 Provider |
| `dashscope` | 阿里云百炼 / DashScope |
| `gemini` | Google Gemini |
| `anthropic` | Anthropic Claude |
| `ollama` | 本地或远程 Ollama |

`protocol` 为空时使用厂商 key 本身。例如厂商 key 写成 `deepseek` 时可以省略 `protocol`；
厂商 key 写成 `relay` 时则必须写 `protocol: openai`。

## 配置结构

```yaml
loongmain:
  model-router:
    chat:
      default-provider: deepseek
      providers:
        deepseek:
          protocol: deepseek
          base-url: https://api.deepseek.com
          api-key: ${DEEPSEEK_API_KEY}
          endpoint-path: /chat/completions
          stream: true
          enable-thinking: true
          options:
            contextWindowSize: 65536
          components:
            - type: io.agentscope.core.model.GenerateOptions
              properties:
                temperature: 0.7
          default-model: chat
          models:
            chat:
              model-name: deepseek-chat
              endpoint-path: /chat/completions
              stream: true
              enable-thinking: false
              options:
                contextWindowSize: 131072
              components:
                - type: io.agentscope.core.model.GenerateOptions
                  properties:
                    temperature: 0.3
                    maxTokens: 8192
```

### 厂商级字段

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `protocol` | 否 | AgentScope Provider 协议；为空时使用厂商 key |
| `base-url` | 否 | 厂商 Base URL；为空时使用 Provider 默认值 |
| `api-key` | 否 | 厂商 API Key；为空时由 Provider 读取对应环境变量 |
| `endpoint-path` | 否 | 厂商级默认端点路径 |
| `stream` | 否 | 厂商级默认流式开关 |
| `enable-thinking` | 否 | 厂商级默认思考/推理开关 |
| `options` | 否 | 传给 `ModelCreationContext.options` 的厂商级预置参数 |
| `components` | 否 | 传给 `ModelCreationContext.components` 的厂商级预置组件 |
| `default-model` | 否 | 该厂商默认模型别名；为空时使用 `models` 的第一个 key |
| `models` | 是 | 模型表，key 为业务侧模型别名 |

### 模型级字段

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `model-name` | 是 | 服务端真实模型名 |
| `protocol` | 否 | 覆盖厂商级协议 |
| `endpoint-path` | 否 | 覆盖厂商级端点路径 |
| `stream` | 否 | 覆盖厂商级流式开关 |
| `enable-thinking` | 否 | 覆盖厂商级思考开关 |
| `options` | 否 | 与厂商级 `options` 按 key 合并，模型级优先 |
| `components` | 否 | 与厂商级 `components` 按组件类型合并，模型级优先 |

`base-url` 和 `api-key` 是厂商级配置，同一厂商下的模型共享。`protocol` 支持模型级覆盖，
因此可以在同一厂商下为不同模型选用不同 Provider。

### 预置参数 options

`options` 写入 AgentScope `ModelCreationContext.options`，由具体 Provider 消费。
AgentScope 2.0.5 已知的 option 包括：

| option | 类型 | 使用方 |
| --- | --- | --- |
| `contextWindowSize` | 整数 | OpenAI 兼容、DashScope、Gemini、Anthropic、Ollama |
| `nativeStructuredOutput` | 布尔 | OpenAI 兼容、DashScope |
| `nativeStructuredOutputWithTools` | 布尔 | OpenAI 兼容、DashScope |
| `strictJsonSchema` | 布尔 | OpenAI 兼容 |
| `supportsToolChoiceSpecific` | 布尔 | OpenAI 兼容 |
| `enableSearch` / `enableEncrypt` | 布尔 | DashScope |
| `vertexAI` / `project` / `location` | 布尔 / 字符串 / 字符串 | Gemini |
| `authToken` | 字符串 | Anthropic |
| `endpointType` | 字符串 | DashScope |
| `multimodalModelPatterns` | 字符串集合 | DashScope |

`temperature`、`maxTokens`、`topP`、`reasoningEffort` 等**生成参数**不是
`ModelCreationContext.options` 的内容，应放在 `GenerateOptions` 组件中，例如：

```yaml
components:
  - type: io.agentscope.core.model.GenerateOptions
    properties:
      temperature: 0.7
      maxTokens: 4096
      reasoningEffort: high
```

`.properties` 文件中布尔/数字值可能被绑定为字符串；Starter 会按 AgentScope 2.0.5 已知
option key 纠正类型。复杂结构（如 `multimodalModelPatterns` 列表）建议直接使用 YAML。

### 预置组件 components

`components` 写入 `ModelCreationContext.components`。每项支持两种来源，二选一：

```yaml
components:
  # 1) 由 Starter 创建：通过公共 builder()/build() 或可绑定构造器绑定属性
  - type: io.agentscope.core.model.GenerateOptions
    properties:
      temperature: 0.7
      maxTokens: 4096

  - type: io.agentscope.core.model.transport.ProxyConfig
    properties:
      type: HTTP
      host: proxy.example.com
      port: 8080

  # 2) 引用 Spring Bean：适合接口/无法直接绑定的组件
  - type: io.agentscope.core.model.transport.HttpTransport
    bean: jdkHttpTransport
```

```java
@Bean
HttpTransport jdkHttpTransport() {
    return JdkHttpTransport.builder().build();
}
```

规则：

- 每项必须配置 `type`，取值为 AgentScope 消费组件时查找的类型全限定名；
- `bean` 与 `properties` 互斥；
- `properties` 的 key 使用组件 builder 方法名或 JavaBean 属性名，支持 kebab-case、camelCase；
- 组件 `properties` 绑定失败会在第一次获取对应模型时抛出异常，并带上厂商/模型信息；
- `type` 由配置指定，请只使用可信配置，避免通过配置实例化非预期的类；
- 同一类型组件在模型级和厂商级同时出现时，模型级**整体替换**厂商级同类型组件，而不是逐属性合并。

## 使用

```java
@Autowired
ChatModelRouter router;

Model model = router.getModel("deepseek", "chat");
// 或使用当前激活厂商的默认模型
Model defaultModel = router.getModel();

ReActAgent agent = ReActAgent.builder()
        .name("assistant")
        .model(model)
        .build();
```

运行时切换默认厂商：

```java
router.switchProvider("relay");
Model model = router.getModel();
```

查询可用配置：

```java
router.currentProvider();
router.providers();
router.modelKeys("deepseek");
router.defaultModelKeyOf("deepseek");
```

## 行为说明

- 模型按「厂商 key + 模型别名」缓存，同一配置只创建一次；配置对象在启动后视为只读；
- 模型按需创建，应用启动时不会创建模型，也不会注册额外的 `Model` Bean，因此不会与
  `agentscope-*-spring-boot-starter` 自动配置的 `Model` Bean 冲突；
- 未识别的配置项会绑定失败，避免拼写错误被静默忽略；
- 只有第一次获取某个模型时才校验该模型的 `model-name`、组件和 Provider；
- 完整示例见 [application-example.yml](src/main/resources/application-example.yml)。

## 开发与构建

要求 JDK 21。本项目依赖父 POM；父 POM 已配置 GPG 签名和 Maven Central 发布插件，
因此本地不发布时使用 `-Dgpg.skip=true` 跳过签名：

```bash
# 1. 先安装父 POM 到本地仓库
mvn -f ../agent-starter-parent/pom.xml clean install -Dgpg.skip=true

# 2. 构建并测试当前 Starter
mvn -f pom.xml clean verify -Dgpg.skip=true
```

如果父项目和本项目不在同一父目录，先 `deploy` 父 POM，并将本项目 POM 的
`<relativePath>` 去掉或置空。

## 发布

本项目已配置 source/javadoc 生成和 Maven Central 发布：

- `maven-source-plugin` 生成 `-sources.jar`；
- `maven-javadoc-plugin` 生成 `-javadoc.jar`；
- `maven-gpg-plugin` 在 `verify` 阶段签名；
- `central-publishing-maven-plugin` 自动发布并等待发布完成。

前提是父项目 `agent-starter-parent` 的对应版本已经发布到 Maven Central 或 Central snapshot。发布顺序：

1. 在 IDEA 打开父项目，Maven 工具窗口执行 `clean` → `deploy`，等待完成；
2. 在 IDEA 打开本项目，Maven 工具窗口执行 `clean` → `deploy`。

也可以使用命令行：

```bash
mvn -f ../agent-starter-parent/pom.xml clean deploy
mvn -f pom.xml clean deploy
```

`deploy` 需要本机 GPG 私钥可用，并且 IDEA 使用的 `settings.xml` 中包含 server id 为
`central` 的 Portal User Token。完整的环境准备步骤见父项目 README。

## License

本项目使用 [Apache License, Version 2.0](LICENSE)。
