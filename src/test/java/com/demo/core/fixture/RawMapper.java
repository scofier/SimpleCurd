package com.demo.core.fixture;

import com.demo.core.BaseMapper;

/**
 * 使用原始类型的 Mapper 接口，用于覆盖 entityType 无法解析泛型实参的异常分支。
 */
public interface RawMapper extends BaseMapper {

    void ping();
}
