package com.demo.web;

import com.demo.core.BaseMapper;
import com.demo.core.Dal;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Specification of {@code SimpleCurdController} (requirement cases C1 - C4).
 *
 * <p>The controller is instantiated directly and its mapper is injected reflectively; the
 * {@code Dal} static application context is plugged with a mock so the endpoints never touch a
 * real data source (no {@code @SpringBootTest}, which would initialise MySQL).</p>
 */
class SimpleCurdControllerTest {

    private SimpleCurdController controller;
    private SqlSession session;
    private Configuration configuration;

    @BeforeEach
    void setUp() {
        controller = new SimpleCurdController();
        session = mock(SqlSession.class);
        configuration = new Configuration();
        when(session.getConfiguration()).thenReturn(configuration);

        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getBean(SqlSession.class)).thenReturn(session);
        ReflectionTestUtils.setField(Dal.class, "applicationContext", context);
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(Dal.class, "applicationContext", null);
    }

    private static String normalize(String sql) {
        return sql == null ? null : sql.replaceAll("\\s+", " ").trim();
    }

    private static User user(String name, String phone) {
        User u = new User();
        u.setName(name);
        u.setPhone(phone);
        return u;
    }

    /** C1: /test1 delegates straight to the injected mapper. */
    @Test
    void test1_should_delegate_to_userBaseMapper_select() {
        @SuppressWarnings("unchecked")
        BaseMapper<User> mapper = mock(BaseMapper.class);
        ReflectionTestUtils.setField(controller, "userBaseMapper", mapper);

        User criteria = user("Tom", "110");
        Object rows = Collections.singletonList(criteria);
        doReturn(rows).when(mapper).select(any());

        assertThat(controller.test1(criteria)).isSameAs(rows);
        verify(mapper).select(criteria);
    }

    /** C2: /test2 runs the custom sql and keeps the entity as the parameter object. */
    @Test
    void test2_should_query_custom_sql_with_where_name() {
        User criteria = user("Tom", "110");
        doReturn(Collections.singletonList(criteria)).when(session).selectList(anyString(), any());

        controller.test2(criteria);

        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        verify(session).selectList(id.capture(), eq(criteria));

        MappedStatement statement = configuration.getMappedStatement(id.getValue());
        String sql = statement.getBoundSql(criteria).getSql();
        assertThat(normalize(sql)).contains("SELECT id,name FROM user")
                .contains("WHERE (name=?)");
        assertThat(statement.getBoundSql(criteria).getParameterMappings())
                .extracting(pm -> pm.getProperty())
                .contains("name");
    }

    /** C3: /test3 keeps the commented WHERE branch inactive - no phone condition. */
    @Test
    void test3_should_keep_commented_where_branch_inactive() {
        User criteria = user("Tom", "110");
        doReturn(Collections.singletonList(criteria)).when(session).selectList(anyString(), any());

        controller.test3(criteria);

        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        verify(session).selectList(id.capture(), eq(criteria));

        MappedStatement statement = configuration.getMappedStatement(id.getValue());
        String sql = normalize(statement.getBoundSql(criteria).getSql());
        assertThat(sql).isEqualTo("SELECT id,name FROM user WHERE (name=?)");
        assertThat(sql).doesNotContain("phone");
    }

    /** C4: /test4 forwards the id array untouched to selectByColumn. */
    @Test
    void test4_should_select_by_column_name_with_ids() {
        doReturn(Collections.<User>emptyList()).when(session).selectList(anyString(), any());

        String[] typed = new String[]{"1", "2"};
        controller.test4(typed);

        ArgumentCaptor<String> id = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> param = ArgumentCaptor.forClass(Object.class);
        verify(session).selectList(id.capture(), param.capture());
        assertThat(id.getValue()).startsWith("SELECT." + User.class.getName() + ".");
        assertThat(param.getValue()).isSameAs((Object) typed);
    }
}
