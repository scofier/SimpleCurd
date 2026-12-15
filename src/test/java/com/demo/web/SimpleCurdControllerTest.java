package com.demo.web;

import com.demo.core.BaseMapper;
import com.demo.core.Dal;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationContext;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * R7：{@link SimpleCurdController} 4 个端点的委托与返回行为。
 *
 * <p>不启动 Spring 上下文：test1 直接注入 mock BaseMapper；
 * test2/test3/test4 通过反射临时替换 {@code Dal.applicationContext}，测试结束恢复原值。</p>
 */
class SimpleCurdControllerTest {

    private SimpleCurdController controller;

    private ApplicationContext originalApplicationContext;

    private ApplicationContext applicationContext;

    private Configuration configuration;

    private SqlSession sqlSession;

    @BeforeEach
    void setUp() throws Exception {
        controller = new SimpleCurdController();
        originalApplicationContext = readApplicationContext();

        configuration = new Configuration();
        sqlSession = mock(SqlSession.class);
        when(sqlSession.getConfiguration()).thenReturn(configuration);

        applicationContext = mock(ApplicationContext.class);
        when(applicationContext.getBean(SqlSession.class)).thenReturn(sqlSession);
    }

    @AfterEach
    void tearDown() throws Exception {
        writeApplicationContext(originalApplicationContext);
    }

    @Test
    void test1DelegatesToInjectedBaseMapper() {
        @SuppressWarnings("unchecked")
        BaseMapper<User> mapper = mock(BaseMapper.class);
        controller.userBaseMapper = mapper;
        User user = user("google");
        List<User> expected = Collections.singletonList(user);
        when(mapper.select(any())).thenReturn(expected);

        Object result = controller.test1(user);

        assertThat(result).isSameAs(expected);
        verify(mapper).select(same(user));
    }

    @Test
    void test2QueriesThroughDalAndReturnsSessionResult() {
        writeApplicationContext(applicationContext);
        User user = user("google");
        List<User> expected = new ArrayList<>();
        expected.add(user);
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        Object result = controller.test2(user);

        assertThat(result).isSameAs(expected);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectList(captor.capture(), same(user));
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void test3QueriesThroughDalAndReturnsSessionResult() {
        writeApplicationContext(applicationContext);
        User user = user("google");
        List<User> expected = new ArrayList<>();
        expected.add(user);
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        Object result = controller.test3(user);

        assertThat(result).isSameAs(expected);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectList(captor.capture(), same(user));
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    @Test
    void test4DelegatesToSelectByColumnWithNameColumnAndIds() {
        writeApplicationContext(applicationContext);
        String[] ids = new String[]{"a", "b"};
        List<User> expected = new ArrayList<>();
        doReturn(expected).when(sqlSession).selectList(anyString(), any());

        Object result = controller.test4(ids);

        assertThat(result).isSameAs(expected);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(sqlSession).selectList(captor.capture(), same(ids));
        assertThat(captor.getValue()).startsWith(SqlCommandType.SELECT.toString());
        assertThat(configuration.hasStatement(captor.getValue(), false)).isTrue();
    }

    private User user(String name) {
        User user = new User();
        user.setName(name);
        return user;
    }

    private static ApplicationContext readApplicationContext() {
        try {
            Field field = Dal.class.getDeclaredField("applicationContext");
            field.setAccessible(true);
            try {
                return (ApplicationContext) field.get(null);
            } finally {
                field.setAccessible(false);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("读取 Dal.applicationContext 失败", e);
        }
    }

    private static void writeApplicationContext(ApplicationContext context) {
        try {
            Field field = Dal.class.getDeclaredField("applicationContext");
            field.setAccessible(true);
            try {
                field.set(null, context);
            } finally {
                field.setAccessible(false);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("写入 Dal.applicationContext 失败", e);
        }
    }
}
