package com.demo.core.fixture;

import javax.persistence.Column;
import javax.persistence.Transient;

/**
 * 测试专用实体：覆盖驼峰列名、@Column 自定义列名、@Column 空列名、@Transient 忽略字段。
 */
public class SampleEntity {

    private String id;

    private String name;

    private String phoneNumber;

    @Column(name = "custom_col")
    private String customCol;

    @Column(name = "")
    private String emptyColumn;

    @Transient
    private String ignored;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getCustomCol() {
        return customCol;
    }

    public void setCustomCol(String customCol) {
        this.customCol = customCol;
    }

    public String getEmptyColumn() {
        return emptyColumn;
    }

    public void setEmptyColumn(String emptyColumn) {
        this.emptyColumn = emptyColumn;
    }

    public String getIgnored() {
        return ignored;
    }

    public void setIgnored(String ignored) {
        this.ignored = ignored;
    }
}
