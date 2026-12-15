package com.demo.core.fixture;

/**
 * 子类字段收集用夹具，验证 {@code Util.getFields} 会收集父类声明字段并在 Object 处终止。
 */
public class ChildEntity extends ParentEntity {

    private String childField;

    public String getChildField() {
        return childField;
    }

    public void setChildField(String childField) {
        this.childField = childField;
    }
}
