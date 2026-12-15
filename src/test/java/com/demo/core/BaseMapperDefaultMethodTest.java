package com.demo.core;

import com.demo.core.fixture.SampleEntity;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R5：{@link BaseMapper} default 方法 selectByIds / exist / upsert 的委托行为。
 */
class BaseMapperDefaultMethodTest {

    @Test
    void selectByIdsDelegatesToSelectByColumnWithIdColumn() {
        StubMapper mapper = new StubMapper();
        Serializable[] ids = new Serializable[]{"1", "2"};
        List<SampleEntity> expected = Collections.singletonList(new SampleEntity());
        mapper.selectByColumnResult = expected;

        List<SampleEntity> result = mapper.selectByIds(ids);

        assertThat(mapper.lastColumn).isEqualTo("id");
        assertThat(mapper.lastIds).isSameAs(ids);
        assertThat(result).isSameAs(expected);
    }

    @Test
    void existReturnsTrueWhenCountIsPositive() {
        StubMapper mapper = new StubMapper();
        mapper.countResult = 5L;

        assertThat(mapper.exist(new SampleEntity())).isTrue();
        assertThat(mapper.countCalls).isEqualTo(1);
    }

    @Test
    void existReturnsFalseWhenCountIsZero() {
        StubMapper mapper = new StubMapper();
        mapper.countResult = 0L;

        assertThat(mapper.exist(new SampleEntity())).isFalse();
    }

    @Test
    void existReturnsFalseWhenCountIsNull() {
        StubMapper mapper = new StubMapper();
        mapper.countResult = null;

        assertThat(mapper.exist(new SampleEntity())).isFalse();
    }

    @Test
    void upsertUpdatesWhenEntityExists() {
        StubMapper mapper = new StubMapper();
        mapper.countResult = 1L;
        mapper.updateResult = 7;

        Integer result = mapper.upsert(new SampleEntity());

        assertThat(result).isEqualTo(7);
        assertThat(mapper.updateCalls).isEqualTo(1);
        assertThat(mapper.insertCalls).isZero();
    }

    @Test
    void upsertInsertsWhenEntityDoesNotExist() {
        StubMapper mapper = new StubMapper();
        mapper.countResult = 0L;
        mapper.insertResult = 9;

        Integer result = mapper.upsert(new SampleEntity());

        assertThat(result).isEqualTo(9);
        assertThat(mapper.insertCalls).isEqualTo(1);
        assertThat(mapper.updateCalls).isZero();
    }

    /**
     * 手写测试桩，避免 Mockito 处理 default 方法的复杂度。
     */
    static class StubMapper implements BaseMapper<SampleEntity> {

        private String lastColumn;
        private Serializable[] lastIds;
        private int countCalls;
        private int updateCalls;
        private int insertCalls;
        private Long countResult;
        private Integer updateResult = 0;
        private Integer insertResult = 0;
        private List<SampleEntity> selectByColumnResult = Collections.emptyList();

        @Override
        public List<SampleEntity> selectByColumn(String column, Serializable[] ids) {
            this.lastColumn = column;
            this.lastIds = ids;
            return selectByColumnResult;
        }

        @Override
        public Long count(SampleEntity criteria) {
            this.countCalls++;
            return countResult;
        }

        @Override
        public Integer updateById(SampleEntity entity) {
            this.updateCalls++;
            return updateResult;
        }

        @Override
        public Integer insert(SampleEntity entity) {
            this.insertCalls++;
            return insertResult;
        }

        @Override
        public Integer batchInsert(List<SampleEntity> entities) {
            return 0;
        }

        @Override
        public Integer update(SampleEntity entity) {
            return 0;
        }

        @Override
        public Integer deleteById(Serializable id) {
            return 0;
        }

        @Override
        public Integer delete(SampleEntity criteria) {
            return 0;
        }

        @Override
        public SampleEntity selectById(Serializable id) {
            return null;
        }

        @Override
        public List<SampleEntity> selectAll(String orderBy) {
            return Collections.emptyList();
        }

        @Override
        public List<SampleEntity> select(SampleEntity criteria) {
            return Collections.emptyList();
        }

        @Override
        public SampleEntity selectOne(SampleEntity criteria) {
            return null;
        }

        @Override
        public List<SampleEntity> query(Function<BaseMapper.SQL, BaseMapper.SQL> sqlBuild, Object criteria) {
            return Collections.emptyList();
        }
    }
}
