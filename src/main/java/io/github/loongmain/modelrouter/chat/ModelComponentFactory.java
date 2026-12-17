package io.github.loongmain.modelrouter.chat;

import io.github.loongmain.modelrouter.chat.config.ChatModelRouterProperties.ComponentConfig;
import org.springframework.beans.BeanUtils;
import org.springframework.boot.context.properties.bind.BindResult;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.util.ClassUtils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * 把配置文件中的 component 声明转换为 {@code ModelCreationContext.components} 条目。
 *
 * <p>一个 component 可以引用 Spring Bean，也可以按类型和属性创建。按类型创建时优先使用
 * 组件类的 public static {@code builder()}，把属性绑定到 builder 后调用 {@code build()}；
 * 没有 builder 时退化为 Spring Boot Binder 直接绑定组件对象。
 */
final class ModelComponentFactory {

    private final Function<String, Object> beanResolver;

    ModelComponentFactory(Function<String, Object> beanResolver) {
        this.beanResolver = Objects.requireNonNull(beanResolver, "beanResolver");
    }

    Map<Class<?>, Object> resolveComponents(List<ComponentConfig> components) {
        Map<Class<?>, Object> resolved = new LinkedHashMap<>();
        if (components == null) {
            return resolved;
        }
        for (ComponentConfig component : components) {
            if (component == null) {
                continue;
            }
            Class<?> type = componentType(component);
            Object instance = componentInstance(component, type);
            resolved.put(type, instance);
        }
        return resolved;
    }

    private Class<?> componentType(ComponentConfig component) {
        String typeName = trimToNull(component.getType());
        if (typeName == null) {
            throw new IllegalArgumentException(
                    "component.type 不能为空；它必须是 AgentScope 消费组件时使用的类型全限定名");
        }
        try {
            return ClassUtils.forName(typeName, ClassUtils.getDefaultClassLoader());
        } catch (ClassNotFoundException | LinkageError ex) {
            throw new IllegalArgumentException("无法加载 component 类型: " + typeName, ex);
        }
    }

    private Object componentInstance(ComponentConfig component, Class<?> type) {
        String beanName = trimToNull(component.getBean());
        Map<String, Object> properties = component.getProperties() == null
                ? Map.of()
                : component.getProperties();

        if (beanName != null) {
            if (!properties.isEmpty()) {
                throw new IllegalArgumentException("component " + type.getName()
                        + " 同时配置了 bean 和 properties，只能二选一");
            }
            return resolveBean(beanName, type);
        }

        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            throw new IllegalArgumentException("component 类型 " + type.getName()
                    + " 是接口或抽象类，请通过 bean 引用 Spring 容器中的实现");
        }
        return instantiate(type, properties);
    }

    private Object resolveBean(String beanName, Class<?> type) {
        Object bean;
        try {
            bean = beanResolver.apply(beanName);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("无法解析 component Bean '" + beanName + "' ("
                    + type.getName() + "): " + ex.getMessage(), ex);
        }
        if (bean == null) {
            throw new IllegalArgumentException("component Bean '" + beanName + "' 不存在");
        }
        if (!type.isInstance(bean)) {
            throw new IllegalArgumentException("component Bean '" + beanName + "' 的类型 "
                    + bean.getClass().getName() + " 不是 " + type.getName());
        }
        return bean;
    }

    private Object instantiate(Class<?> type, Map<String, Object> properties) {
        Method builderFactory = findBuilderFactory(type);
        if (builderFactory != null) {
            return buildWithBuilder(type, builderFactory, properties);
        }

        if (properties.isEmpty()) {
            try {
                return BeanUtils.instantiateClass(type);
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("无法实例化 component " + type.getName()
                        + "：请提供 builder()、可绑定构造器，或改用 bean 配置", ex);
            }
        }

        Binder binder = new Binder(new MapConfigurationPropertySource(flatten(properties)));
        BindResult<?> result = binder.bind(ConfigurationPropertyName.EMPTY, Bindable.of(type));
        if (!result.isBound()) {
            throw new IllegalArgumentException("无法绑定 component " + type.getName()
                    + " 的属性；请提供 builder()，或改用 bean 配置");
        }
        return result.get();
    }

    private Object buildWithBuilder(Class<?> componentType,
                                    Method builderFactory,
                                    Map<String, Object> properties) {
        Object builder = invoke(builderFactory, null);
        Binder binder = new Binder(new MapConfigurationPropertySource(flatten(properties)));

        for (Map.Entry<String, Object> entry : properties.entrySet()) {
            String property = entry.getKey();
            Method setter = findBuilderMethod(builder.getClass(), property);
            if (setter == null) {
                throw new IllegalArgumentException("component " + componentType.getName()
                        + " 的 builder 不支持属性 '" + property + "'");
            }
            Object value = bindValue(binder, property, entry.getValue(), setter);
            invoke(setter, builder, value);
        }

        Method build = findBuildMethod(builder.getClass(), componentType);
        if (build == null) {
            throw new IllegalArgumentException("component " + componentType.getName()
                    + " 的 builder 缺少 public build() 方法");
        }
        return invoke(build, builder);
    }

    private Object bindValue(Binder binder,
                             String property,
                             Object configuredValue,
                             Method setter) {
        Bindable<?> target = Bindable.of(
                ResolvableType.forMethodParameter(new MethodParameter(setter, 0)));
        BindResult<?> result = binder.bind(toKebabCase(property), target);
        if (result.isBound()) {
            return result.get();
        }
        if (configuredValue == null) {
            return null;
        }
        if (setter.getParameterTypes()[0].isInstance(configuredValue)) {
            return configuredValue;
        }
        throw new IllegalArgumentException("无法把 component 属性 '" + property + "' 的值 "
                + configuredValue + " 绑定为 " + setter.getParameterTypes()[0].getName());
    }

    private static Method findBuilderFactory(Class<?> type) {
        try {
            Method method = type.getMethod("builder");
            if (Modifier.isStatic(method.getModifiers())
                    && method.getParameterCount() == 0
                    && method.getReturnType() != Void.TYPE) {
                return method;
            }
        } catch (NoSuchMethodException ignored) {
            // Fall back to direct binding or default construction.
        }
        return null;
    }

    private static Method findBuilderMethod(Class<?> builderType, String property) {
        String expected = canonical(property);
        Method relaxedMatch = null;
        for (Method method : builderType.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1) {
                continue;
            }
            if (method.getName().equals(property)) {
                return method;
            }
            if (canonical(method.getName()).equals(expected) && relaxedMatch == null) {
                relaxedMatch = method;
            }
        }
        return relaxedMatch;
    }

    private static Method findBuildMethod(Class<?> builderType, Class<?> componentType) {
        try {
            Method method = builderType.getMethod("build");
            if (method.getParameterCount() == 0
                    && componentType.isAssignableFrom(method.getReturnType())) {
                return method;
            }
        } catch (NoSuchMethodException ignored) {
            // Return null so the caller can produce a useful message.
        }
        return null;
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (IllegalAccessException ex) {
            throw new IllegalArgumentException("无法访问方法 " + method.toGenericString(), ex);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getTargetException();
            throw new IllegalArgumentException("调用方法 " + method.toGenericString() + " 失败: "
                    + cause.getMessage(), cause);
        }
    }

    private static Map<String, Object> flatten(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        source.forEach((key, value) -> flattenInto(key, value, result));
        return result;
    }

    private static void flattenInto(String key, Object value, Map<String, Object> result) {
        if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                result.put(key, map);
                return;
            }
            map.forEach((childKey, childValue) ->
                    flattenInto(key + "." + childKey, childValue, result));
            return;
        }
        result.put(key, value);
    }

    private static String canonical(String value) {
        StringBuilder canonical = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                canonical.append(Character.toLowerCase(ch));
            }
        }
        return canonical.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * Spring Boot 4 的 ConfigurationPropertyName 只接受 canonical（小写、kebab-case）名称，
     * 而组件属性通常按 builder 方法名写成 camelCase。这里转换为 Binder 可接受的名称，
     * 数据源一侧仍由 Spring Boot 的 relaxed binding 完成匹配。
     */
    private static String toKebabCase(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '_' || ch == ' ') {
                ch = '-';
            }
            if (Character.isUpperCase(ch)) {
                if (!result.isEmpty() && result.charAt(result.length() - 1) != '-') {
                    result.append('-');
                }
                result.append(Character.toLowerCase(ch));
            } else if (Character.isLetterOrDigit(ch) || ch == '-') {
                result.append(Character.toLowerCase(ch));
            }
        }
        return result.toString();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
