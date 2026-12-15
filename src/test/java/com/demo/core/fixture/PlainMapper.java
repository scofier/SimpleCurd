package com.demo.core.fixture;

/**
 * 不继承 BaseMapper 的接口，用于覆盖 entityType 的异常分支。
 */
public interface PlainMapper {

    void ping();
}
