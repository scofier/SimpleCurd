package com.demo.core.fixture;

import com.demo.core.BaseMapper;

/**
 * 带泛型实参的测试 Mapper，供 ProviderContext 解析 BaseMapper 泛型实体。
 */
public interface SampleEntityMapper extends BaseMapper<SampleEntity> {
}
