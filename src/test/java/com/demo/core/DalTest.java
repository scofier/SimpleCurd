package com.demo.core;

import com.demo.web.User;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Specification of {@code Dal} / {@code Dal.Executor} (requirement cases D1 - D9).
 *
 * <p>Only the {@code SqlSession} is mocked; a real, offline MyBatis {@code Configuration} is
 * used so the mapped statement cache and the generated {@code BoundSql} are the production
 * ones. Every test builds its own {@code Configuration} to avoid statement pollution.</p>
 */
class DalTest {

    private SqlSession session;
    private Configuration configuration;
    private BaseMapper.TableInfo userTable;
    private Dal.Executor<User> executor;

    @BeforeEach
    void setUp() {
        session = mock(SqlSession.class);
        configuration = new Configuration();
        when(session.getConfiguration()).thenReturn(configuration);
        userTable = BaseMapper.Util.tableInfo(User.class);
        executor = Dal.with(User.class, session);
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(Dal.class, "applicationContext", null);
    }

    private static User user(String id, String name, String phone) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setPhone(phone);
        return u;
    }

    private static String msId(String command, Class<?> parameterType, String sql) {
        return command + "." + parameterType.getName() + "." + sql.hashCode();
    }

    /** D1: the overload with an explicit session builds an executor bound to the entity. */
    @Test
    void with_class_and_session_should_return_executor_with_table() {
        assertThat(executor).isInstanceOf(BaseMapper.class);
        assertThat(executor.table.getEntityClass()).isEqualTo(User.class);
        assertThat(executor.table.getTableName()).isEqualTo("user");
    }

    /**
     * D2: the mapped statement id is
     * {@code COMMAND.<parameterType>.<hash of the script wrapped sql>}.
     */
    @Test
    void execute_should_build_msId_from_command_parameterType_and_sql_hash() {
        String sql = new BaseMapper.SelectByIdSqlProvider().buildSql("1", userTable);
        String expected = msId("SELECT", User.class, sql);
        doReturn(user("1", "Tom", "110")).when(session).selectOne(anyString(), any());

        assertThat(executor.selectById("1")).isNotNull();

        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        verify(session).selectOne(id.capture(), eq("1"));
        assertThat(id.getValue()).isEqualTo(expected);
        assertThat(configuration.hasStatement(expected, false)).isTrue();
    }

    /** D3: a second identical call reuses the cached mapped statement. */
    @Test
    void execute_should_cache_mapped_statement_on_second_call() {
        String expected = msId("SELECT", User.class,
                new BaseMapper.SelectByIdSqlProvider().buildSql("1", userTable));
        doReturn(user("1", "Tom", "110")).when(session).selectOne(anyString(), any());

        executor.selectById("1");
        executor.selectById("1");

        assertThat(configuration.hasStatement(expected, false)).isTrue();
        long registered = configuration.getMappedStatementNames().stream()
                .filter(name -> name.startsWith("SELECT." + User.class.getName() + "."))
                .count();
        assertThat(registered).isEqualTo(1);
    }

    /** D4a: list returning methods delegate to {@code SqlSession#selectList}. */
    @Test
    void selectList_methods_should_delegate_to_selectList() {
        User criteria = user(null, "Tom", null);
        List<User> rows = Collections.singletonList(criteria);
        doReturn(rows).when(session).selectList(anyString(), any());

        assertThat(executor.select(criteria)).isSameAs(rows);
        assertThat(executor.selectAll(null)).isSameAs(rows);
        assertThat(executor.selectAll("name ASC")).isSameAs(rows);
        assertThat(executor.selectByColumn("name", new Serializable[]{"a"}))
                .isSameAs(rows);

        ArgumentCaptor<Object> params = ArgumentCaptor.forClass(Object.class);
        verify(session, org.mockito.Mockito.times(4))
                .selectList(anyString(), params.capture());
        assertThat(params.getAllValues().get(0)).isSameAs(criteria);
    }

    /** D4b: single row returning methods delegate to {@code SqlSession#selectOne}. */
    @Test
    void selectOne_methods_should_delegate_to_selectOne() {
        User criteria = user("1", "Tom", "110");
        doReturn(criteria).when(session).selectOne(anyString(), any());

        assertThat(executor.selectById("1")).isSameAs(criteria);
        assertThat(executor.selectOne(criteria)).isSameAs(criteria);

        doReturn(7L).when(session).selectOne(anyString(), eq((Object) criteria));
        assertThat(executor.count(criteria)).isEqualTo(7L);
    }

    /**
     * D4c: write methods map onto insert/update/delete. Known gap: {@code updateById} uses the
     * selective provider as well, i.e. {@code UpdateSqlProvider} is dead code on the Dal path.
     */
    @Test
    void write_methods_should_delegate_to_insert_update_delete() {
        User criteria = user("1", "Tom", "110");
        doReturn(1).when(session).insert(anyString(), any());
        doReturn(2).when(session).update(anyString(), any());
        doReturn(3).when(session).delete(anyString(), any());

        assertThat(executor.insert(criteria)).isEqualTo(1);
        assertThat(executor.update(criteria)).isEqualTo(2);
        assertThat(executor.updateById(criteria)).isEqualTo(2);
        assertThat(executor.delete(criteria)).isEqualTo(3);
        assertThat(executor.deleteById("1")).isEqualTo(3);

        ArgumentCaptor<String> ids = ArgumentCaptor.forClass(String.class);
        verify(session, org.mockito.Mockito.times(2)).update(ids.capture(), eq(criteria));

        String selective = new BaseMapper.UpdateSelectiveSqlProvider()
                .buildSql(criteria, userTable);
        String selectiveId = msId("UPDATE", User.class, selective);
        assertThat(ids.getAllValues()).containsOnly(selectiveId);
    }

    /** D5: {@code query} uses the caller's sql and keeps the criteria as parameter. */
    @Test
    void query_should_use_custom_sql_and_pass_criteria() {
        User criteria = user(null, "Tom", null);
        doReturn(Collections.singletonList(criteria)).when(session).selectList(anyString(), any());

        executor.query(sql -> sql.SELECT("id,name").WHERE("name=#{name}"), criteria);

        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        verify(session).selectList(id.capture(), eq(criteria));

        MappedStatement statement = configuration.getMappedStatement(id.getValue());
        String rendered = TestEntities.normalize(statement.getBoundSql(criteria).getSql());
        assertThat(rendered).isEqualTo("SELECT id,name FROM user WHERE (name=?)");
        assertThat(statement.getBoundSql(criteria).getParameterMappings())
                .extracting(pm -> pm.getProperty())
                .containsExactly("name");
    }

    /** D6a: {@code exist} is true when the criteria select returns rows. */
    @Test
    void exist_should_return_true_when_select_not_empty() {
        doReturn(Collections.singletonList(user("1", "a", "b")))
                .when(session).selectList(anyString(), any());
        assertThat(executor.exist(user(null, "a", null))).isTrue();
    }

    /** D6b: {@code exist} is false for an empty and for a null result. */
    @Test
    void exist_should_return_false_when_select_empty_or_null() {
        doReturn(Collections.emptyList()).when(session).selectList(anyString(), any());
        assertThat(executor.exist(user(null, "a", null))).isFalse();

        doReturn(null).when(session).selectList(anyString(), any());
        assertThat(executor.exist(user(null, "a", null))).isFalse();
    }

    /** D7: batch insert is not supported by the executor. */
    @Test
    void batchInsert_should_throw_not_support() {
        assertThatThrownBy(() -> executor.batchInsert(Arrays.asList(user("1", "a", "b"))))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Not Support");
    }

    /** D8: the static entry point resolves the session from the application context. */
    @Test
    void dalSql_should_query_via_static_application_context() {
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getBean(SqlSession.class)).thenReturn(session);
        ReflectionTestUtils.setField(Dal.class, "applicationContext", context);

        User row = user("1", "Tom", "110");
        doReturn(Collections.singletonList(row)).when(session).selectList(anyString(), any());

        List<User> result = Dal.sql("select * from user", null, User.class);

        assertThat(result).containsExactly(row);
        verify(session).selectList(anyString(), any());
    }

    /** D9a: the default {@code selectByIds} delegates to {@code selectByColumn("id", ids)}. */
    @Test
    void selectByIds_should_delegate_to_selectByColumn_id() {
        @SuppressWarnings("unchecked")
        BaseMapper<User> mapper = mock(BaseMapper.class);
        doCallRealMethod().when(mapper).selectByIds(any());
        List<User> rows = Collections.singletonList(user("1", "a", "b"));
        doReturn(rows).when(mapper).selectByColumn(anyString(), any());

        Serializable[] ids = new Serializable[]{"1", "2"};
        assertThat(mapper.selectByIds(ids)).isSameAs(rows);

        ArgumentCaptor<Serializable[]> captured = ArgumentCaptor.forClass(Serializable[].class);
        verify(mapper).selectByColumn(eq("id"), captured.capture());
        assertThat(captured.getValue()).isSameAs(ids);
    }

    /**
     * D9b: the default {@code exist} depends on {@code count}, unlike the executor override
     * which depends on a non-empty select result.
     */
    @Test
    void exist_default_should_depend_on_count() {
        @SuppressWarnings("unchecked")
        BaseMapper<User> mapper = mock(BaseMapper.class);
        doCallRealMethod().when(mapper).exist(any());
        when(mapper.count(any())).thenReturn(2L, 0L, null);

        assertThat(mapper.exist(user(null, "a", null))).isTrue();
        assertThat(mapper.exist(user(null, "a", null))).isFalse();
        assertThat(mapper.exist(user(null, "a", null))).isFalse();
    }

    /** D9c: the default {@code upsert} updates when the row exists, otherwise inserts. */
    @Test
    void upsert_should_update_when_exists_else_insert() {
        @SuppressWarnings("unchecked")
        BaseMapper<User> existing = mock(BaseMapper.class);
        doCallRealMethod().when(existing).upsert(any());
        when(existing.exist(any())).thenReturn(true);
        when(existing.updateById(any())).thenReturn(4);

        assertThat(existing.upsert(user("1", "a", "b"))).isEqualTo(4);
        verify(existing).updateById(any());

        @SuppressWarnings("unchecked")
        BaseMapper<User> fresh = mock(BaseMapper.class);
        doCallRealMethod().when(fresh).upsert(any());
        when(fresh.exist(any())).thenReturn(false);
        when(fresh.insert(any())).thenReturn(5);

        assertThat(fresh.upsert(user(null, "a", "b"))).isEqualTo(5);
        verify(fresh).insert(any());
        verify(fresh, org.mockito.Mockito.never()).updateById(any());
    }
}
