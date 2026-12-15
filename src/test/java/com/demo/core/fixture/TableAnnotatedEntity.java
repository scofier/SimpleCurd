package com.demo.core.fixture;

import javax.persistence.Table;

/**
 * 带 @Table(name = "t_custom") 的夹具，用于锁定 tableName 当前忽略 @Table 的现状。
 */
@Table(name = "t_custom")
public class TableAnnotatedEntity {

    private String id;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
}
