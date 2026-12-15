package com.demo.core.fixture;

import javax.persistence.Id;

/**
 * 多个 @Id 字段的夹具，验证主键取第一个 @Id 字段。
 */
public class MultiIdEntity {

    @Id
    private String firstId;

    @Id
    private String secondId;

    public String getFirstId() {
        return firstId;
    }

    public void setFirstId(String firstId) {
        this.firstId = firstId;
    }

    public String getSecondId() {
        return secondId;
    }

    public void setSecondId(String secondId) {
        this.secondId = secondId;
    }
}
