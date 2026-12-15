package com.demo.core.fixture;

import javax.persistence.Id;

/**
 * 单个 @Id 字段的夹具。
 */
public class IdEntity {

    @Id
    private String pk;

    private String name;

    public String getPk() {
        return pk;
    }

    public void setPk(String pk) {
        this.pk = pk;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
