package io.github.loongmain.modelrouter.chat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 把 Spring 配置绑定后的 options 规范化为 AgentScope 期望的类型。
 *
 * <p>YAML 会保留布尔、数字和集合类型；但 {@code application.properties} 中所有值最初都是
 * 字符串。AgentScope 2.0.5 的 Provider 使用
 * {@code ModelProviderSupport.intOption/booleanOption/stringOption} 读取 options，
 * 这些辅助方法不会把 String 自动转成 Integer/Boolean。这里只对 AgentScope 2.0.5 已知的
 * option key 做类型转换，避免把 {@code authToken} 这类字符串误转成数字。
 */
final class ChatOptionNormalizer {

    private static final Set<String> BOOLEAN_OPTIONS = Set.of(
            "enableEncrypt",
            "enableSearch",
            "nativeStructuredOutput",
            "nativeStructuredOutputWithTools",
            "strictJsonSchema",
            "vertexAI");

    private static final Set<String> INTEGER_OPTIONS = Set.of("contextWindowSize");

    private static final Set<String> COLLECTION_OPTIONS = Set.of("multimodalModelPatterns");

    private ChatOptionNormalizer() {
    }

    static Map<String, Object> normalize(Map<String, Object> options) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        options.forEach((key, value) -> normalized.put(key, normalizeValue(key, value)));
        return normalized;
    }

    private static Object normalizeValue(String key, Object value) {
        if (value == null) {
            return null;
        }
        if (BOOLEAN_OPTIONS.contains(key)) {
            if (value instanceof Boolean) {
                return value;
            }
            String text = value.toString().trim();
            if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text)) {
                return Boolean.parseBoolean(text);
            }
            throw new IllegalArgumentException("option '" + key + "' 必须是 boolean，实际值: " + value);
        }
        if (INTEGER_OPTIONS.contains(key)) {
            if (value instanceof Number number) {
                return number;
            }
            try {
                return Integer.valueOf(value.toString().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("option '" + key + "' 必须是整数，实际值: " + value, ex);
            }
        }
        if (COLLECTION_OPTIONS.contains(key)) {
            if (value instanceof Collection<?> collection) {
                List<String> result = new ArrayList<>(collection.size());
                collection.forEach(element -> {
                    if (element != null) {
                        result.add(element.toString());
                    }
                });
                return result;
            }
            if (value instanceof String text) {
                List<String> result = new ArrayList<>();
                for (String part : text.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        result.add(trimmed);
                    }
                }
                return result;
            }
            throw new IllegalArgumentException("option '" + key + "' 必须是字符串集合，实际值: " + value);
        }
        return value;
    }
}
