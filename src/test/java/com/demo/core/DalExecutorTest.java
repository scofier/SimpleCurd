package com.demo.core;

import com.demo.core.fixture.SampleEntity;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * R6：{@link Dal#with(Class, SqlSession)} 与 {@link Dal.Executor} 的 SQL 生成、
 * MappedStatement 注册/复用以及 SqlSession 委托。
 *
 * <p>使用 mock {@link SqlSession} + 真实纯内存 {@link Configuration}，不连接数据库。</p>
 */
class DalExecutorTest {

    private Configuration configuration;

    private SqlSession sqlSession;

    private Dal.Executor<SampleEntity> executor;

    @BeforeEach
    void setUp() throws Exception {
        clearTableCache();
        configuration = new Configuration();
        sqlSession = mock(SqlSession.class);
        when(sqlSession.getConfiguration()).thenReturn(configuration);
        executor = Dal.with(SampleEntity.class, sqlSession);
    }

    @Test
    void dalWithReturnsExecutorBuiltFromSqlSessionConfiguration() {
        assertThat(executor).isNotNull();
        verify(sqlSession, atLeastOnce()).getConfiguration();
    }

    @Test
    void selectRegistersSelectStatementAndDelegatesToSelectList() {
        SampleEntity criteria = sample();
        List<SampleEntity> expected = Collections.singletonList(criteria);
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        List<SampleEntity> result = executor.select(criteria);

        String msId = captureSelectListMsId(criteria);
        assertThat(msId).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(msId, false)).isTrue();
        assertThat(result).isSameAs(expected);
    }

    @Test
    void selectAllRegistersSelectStatementAndDelegatesToSelectList() {
        String orderBy = "name ASC";
        List<SampleEntity> expected = new ArrayList<>();
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        List<SampleEntity> result = executor.selectAll(orderBy);

        String msId = captureSelectListMsId(orderBy);
        assertThat(msId).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(msId, false)).isTrue();
        assertThat(result).isSameAs(expected);
    }

    @Test
    void selectByIdRegistersSelectStatementAndDelegatesToSelectOne() {
        Serializable id = "1";
        SampleEntity expected = sample();
        doReturn(expected).when(sqlSession).selectOne(anyString(), any());

        SampleEntity result = executor.selectById(id);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectOne(captor.capture(), same(id));
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
        assertThat(result).isSameAs(expected);
    }

    @Test
    void selectOneRegistersSelectStatementAndDelegatesToSelectOne() {
        SampleEntity criteria = sample();
        doReturn(criteria).when(sqlSession).selectOne(anyString(), any());

        SampleEntity result = executor.selectOne(criteria);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectOne(captor.capture(), same(criteria));
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
        assertThat(result).isSameAs(criteria);
    }

    @Test
    void selectByColumnRegistersSelectStatementAndPassesIdsArrayToSelectList() {
        Serializable[] ids = new Serializable[]{"a", "b"};
        List<SampleEntity> expected = new ArrayList<>();
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        List<SampleEntity> result = executor.selectByColumn("name", ids);

        String msId = captureSelectListMsId(ids);
        assertThat(msId).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(msId, false)).isTrue();
        assertThat(result).isSameAs(expected);
    }

    @Test
    void queryRegistersSelectStatementAndPassesCriteriaToSelectList() {
        SampleEntity criteria = sample();
        List<SampleEntity> expected = new ArrayList<>();
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        List<SampleEntity> result = executor.query(sql -> sql.SELECT("id,name").WHERE("name=#{name}"), criteria);

        String msId = captureSelectListMsId(criteria);
        assertThat(msId).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(msId, false)).isTrue();
        assertThat(result).isSameAs(expected);
    }

    @Test
    void countRegistersSelectStatementAndReturnsSelectOneResult() {
        SampleEntity criteria = sample();
        doReturn(3L).when(sqlSession).selectOne(anyString(), any());

        Long result = executor.count(criteria);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectOne(captor.capture(), same(criteria));
        assertThat(result).isEqualTo(3L);
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void insertRegistersInsertStatementAndDelegatesToInsert() {
        SampleEntity entity = sample();
        when(sqlSession.insert(anyString(), any())).thenReturn(1);

        Integer result = executor.insert(entity);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).insert(captor.capture(), same(entity));
        assertThat(result).isEqualTo(1);
        assertThat(captor.getValue()).startsWith(SqlCommandType.INSERT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void updateByIdRegistersUpdateStatementAndDelegatesToUpdate() {
        SampleEntity entity = sample();
        when(sqlSession.update(anyString(), any())).thenReturn(1);

        Integer result = executor.updateById(entity);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).update(captor.capture(), same(entity));
        assertThat(result).isEqualTo(1);
        assertThat(captor.getValue()).startsWith(SqlCommandType.UPDATE.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void updateRegistersUpdateStatementAndDelegatesToUpdate() {
        SampleEntity entity = sample();
        when(sqlSession.update(anyString(), any())).thenReturn(1);

        Integer result = executor.update(entity);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).update(captor.capture(), same(entity));
        assertThat(result).isEqualTo(1);
        assertThat(captor.getValue()).startsWith(SqlCommandType.UPDATE.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void deleteByIdRegistersDeleteStatementAndDelegatesToDelete() {
        Serializable id = "1";
        when(sqlSession.delete(anyString(), any())).thenReturn(1);

        Integer result = executor.deleteById(id);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).delete(captor.capture(), same(id));
        assertThat(result).isEqualTo(1);
        assertThat(captor.getValue()).startsWith(SqlCommandType.DELETE.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void deleteRegistersDeleteStatementAndDelegatesToDelete() {
        SampleEntity entity = sample();
        when(sqlSession.delete(anyString(), any())).thenReturn(1);

        Integer result = executor.delete(entity);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).delete(captor.capture(), same(entity));
        assertThat(result).isEqualTo(1);
        assertThat(captor.getValue()).startsWith(SqlCommandType.DELETE.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void sameSqlReusesRegisteredMappedStatement() {
        SampleEntity criteria = sample();
        doReturn(Collections.<SampleEntity>emptyList()).when(sqlSession).selectList(anyString(), any());

        executor.select(criteria);
        int sizeAfterFirstCall = configuration.getMappedStatementNames().size();
        executor.select(criteria);
        int sizeAfterSecondCall = configuration.getMappedStatementNames().size();

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession, times(2)).selectList(captor.capture(), any());
        List<String> msIds = captor.getAllValues();
        assertThat(msIds.get(0)).isEqualTo(msIds.get(1));
        assertThat(sizeAfterFirstCall).isPositive();
        assertThat(sizeAfterSecondCall).isEqualTo(sizeAfterFirstCall);
    }

    @Test
    void updateByIdAndUpdateShareTheSameSelectiveUpdateStatement() {
        SampleEntity entity = sample();
        when(sqlSession.update(anyString(), any())).thenReturn(1);

        executor.updateById(entity);
        executor.update(entity);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession, times(2)).update(captor.capture(), same(entity));
        List<String> msIds = captor.getAllValues();
        assertThat(msIds.get(0)).isEqualTo(msIds.get(1));
        assertThat(msIds.get(0)).startsWith(SqlCommandType.UPDATE.toString());
    }

    @Test
    void deleteByCriteriaAndDeleteByIdShareTheSamePrimaryKeyDeleteStatement() {
        SampleEntity entity = sample();
        when(sqlSession.delete(anyString(), any())).thenReturn(1);

        executor.delete(entity);
        executor.deleteById("1");

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession, times(2)).delete(captor.capture(), any());
        List<String> msIds = captor.getAllValues();
        assertThat(msIds.get(0)).isEqualTo(msIds.get(1));
        assertThat(msIds.get(0)).startsWith(SqlCommandType.DELETE.toString());
    }

    @Test
    void executorExistUsesSelectInsteadOfCount() {
        SampleEntity criteria = sample();
        doReturn(Collections.singletonList(criteria)).when(sqlSession).selectList(anyString(), any());

        assertThat(executor.exist(criteria)).isTrue();

        verify(sqlSession).selectList(anyString(), any());
        verify(sqlSession, never()).selectOne(anyString(), any());
    }

    @Test
    void executorExistReturnsFalseWhenSelectReturnsEmptyList() {
        SampleEntity criteria = sample();
        doReturn(Collections.<SampleEntity>emptyList()).when(sqlSession).selectList(anyString(), any());

        assertThat(executor.exist(criteria)).isFalse();
    }

    @Test
    void batchInsertIsNotSupported() {
        assertThatThrownBy(() -> executor.batchInsert(Collections.singletonList(sample())))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Not Support");
    }

    private String captureSelectListMsId(Object expectedParam) {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectList(captor.capture(), same(expectedParam));
        return captor.getValue();
    }

    private SampleEntity sample() {
        SampleEntity entity = new SampleEntity();
        entity.setId("1");
        entity.setName("n");
        return entity;
    }

    private void clearTableCache() throws Exception {
        Field field = BaseMapper.AbstractSqlProviderSupport.class.getDeclaredField("tableCache");
        field.setAccessible(true);
        try {
            Map<?, ?> cache = (Map<?, ?>) field.get(null);
            cache.clear();
        } finally {
            field.setAccessible(false);
        }
    }
}
