package com.demo.core;

import com.demo.core.fixture.InterceptingEntity;
import com.demo.core.fixture.InterceptingEntityMapper;
import com.demo.core.fixture.ProviderContextFactory;
import com.demo.core.fixture.SqlAssert;
import org.apache.ibatis.builder.annotation.ProviderContext;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R3：{@link BaseMapper.Interceptor#prePersist()} 的触发矩阵。
 */
class InterceptorTriggerTest {

    @Test
    void insertSqlProviderTriggersPrePersist() {
        InterceptingEntity entity = newEntity();
        new BaseMapper.InsertSqlProvider().invoke(entity, context());
        assertThat(entity.getPrePersistCount()).isEqualTo(1);
    }

    @Test
    void updateSqlProviderTriggersPrePersist() {
        InterceptingEntity entity = newEntity();
        new BaseMapper.UpdateSqlProvider().invoke(entity, context());
        assertThat(entity.getPrePersistCount()).isEqualTo(1);
    }

    @Test
    void updateSelectiveSqlProviderTriggersPrePersist() {
        InterceptingEntity entity = newEntity();
        new BaseMapper.UpdateSelectiveSqlProvider().invoke(entity, context());
        assertThat(entity.getPrePersistCount()).isEqualTo(1);
    }

    @Test
    void deleteSqlProviderTriggersPrePersist() {
        InterceptingEntity entity = newEntity();
        new BaseMapper.DeleteSqlProvider().invoke(entity, context());
        assertThat(entity.getPrePersistCount()).isEqualTo(1);
    }

    @Test
    void deleteByCriteriaSqlProviderTriggersPrePersist() {
        InterceptingEntity entity = newEntity();
        new BaseMapper.DeleteByCriteriaSqlProvider().invoke(entity, context());
        assertThat(entity.getPrePersistCount()).isEqualTo(1);
    }

    @Test
    void readProvidersDoNotTriggerPrePersist() {
        InterceptingEntity entity = newEntity();
        ProviderContext context = context();

        new BaseMapper.SelectByIdSqlProvider().invoke("1", context);
        new BaseMapper.SelectAllSqlProvider().invoke("id DESC", context);
        new BaseMapper.SelectByCriteriaSqlProvider().invoke(entity, context);
        new BaseMapper.CountByCriteriaSqlProvider().invoke(entity, context);

        Map<String, Object> inParam = new HashMap<>();
        inParam.put("column", "name");
        inParam.put("array", new Serializable[]{"a"});
        new BaseMapper.SelectInSqlProvider().invoke(inParam, context);

        Function<BaseMapper.SQL, BaseMapper.SQL> sqlBuild = sql -> sql.SELECT("id").WHERE("name=#{name}");
        Map<String, Object> sqlParam = new HashMap<>();
        sqlParam.put("sqlBuild", sqlBuild);
        sqlParam.put("entity", entity);
        new BaseMapper.SelectBySqlProvider().invoke(sqlParam, context);

        assertThat(entity.getPrePersistCount()).isZero();
    }

    @Test
    void batchInsertSqlProviderDoesNotTriggerPrePersistBecauseCriteriaIsMap() {
        InterceptingEntity entity = newEntity();
        Map<String, Object> param = new HashMap<>();
        param.put("list", Collections.singletonList(entity));

        String sql = SqlAssert.normalize(new BaseMapper.BatchInsertSqlProvider().invoke(param, context()));

        assertThat(sql).contains("INSERT INTO intercepting_entity");
        assertThat(entity.getPrePersistCount()).isZero();
    }

    private InterceptingEntity newEntity() {
        InterceptingEntity entity = new InterceptingEntity();
        entity.setId("1");
        entity.setName("n");
        return entity;
    }

    private ProviderContext context() {
        return ProviderContextFactory.create(InterceptingEntityMapper.class);
    }
}
