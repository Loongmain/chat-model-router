package io.github.loongmain.modelrouter.chat;

/**
 * 用于验证 component.bean 引用路径的测试组件。
 */
public class TestComponent {

    private final String source;

    public TestComponent(String source) {
        this.source = source;
    }

    public String getSource() {
        return source;
    }
}
