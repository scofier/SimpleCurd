package com.demo.core.fixture;

import com.demo.core.BaseMapper;

import javax.persistence.Transient;

/**
 * 实现 {@link BaseMapper.Interceptor} 的实体，用于统计 prePersist 触发次数。
 */
public class InterceptingEntity implements BaseMapper.Interceptor {

    private String id;

    private String name;

    /**
     * 计数器不参与列映射。
     */
    @Transient
    private int prePersistCount;

    @Override
    public void prePersist() {
        prePersistCount++;
    }

    public int getPrePersistCount() {
        return prePersistCount;
    }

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
}
