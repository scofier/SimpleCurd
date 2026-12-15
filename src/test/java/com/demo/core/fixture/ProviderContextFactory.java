package com.demo.core.fixture;

import org.apache.ibatis.builder.annotation.ProviderContext;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 与 MyBatis 版本解耦的 {@link ProviderContext} 工厂。
 *
 * <p>ProviderContext 的构造器在不同 MyBatis 小版本上存在差异：
 * 新版本为 (Class, Method, Class)，旧版本为 (Class, Method)。
 * 这里通过反射按签名适配，避免测试源码与某个具体版本绑定。</p>
 */
public final class ProviderContextFactory {

    private ProviderContextFactory() {
    }

    public static ProviderContext create(Class<?> mapperType) {
        return create(mapperType, anyMethod(mapperType));
    }

    public static ProviderContext create(Class<?> mapperType, Method method) {
        for (Constructor<?> constructor : ProviderContext.class.getDeclaredConstructors()) {
            Class<?>[] parameterTypes = constructor.getParameterTypes();
            if (parameterTypes.length == 3
                    && parameterTypes[0] == Class.class
                    && parameterTypes[1] == Method.class
                    && parameterTypes[2] == Class.class) {
                return instantiate(constructor, mapperType, method, mapperType);
            }
            if (parameterTypes.length == 3
                    && parameterTypes[0] == Class.class
                    && parameterTypes[1] == Method.class
                    && parameterTypes[2] == String.class) {
                // MyBatis 3.5.3: ProviderContext(Class, Method, String databaseId)
                return instantiate(constructor, mapperType, method, null);
            }
        }
        for (Constructor<?> constructor : ProviderContext.class.getDeclaredConstructors()) {
            Class<?>[] parameterTypes = constructor.getParameterTypes();
            if (parameterTypes.length == 2
                    && parameterTypes[0] == Class.class
                    && parameterTypes[1] == Method.class) {
                return instantiate(constructor, mapperType, method);
            }
        }
        throw new IllegalStateException("当前 MyBatis 版本不存在已知的 ProviderContext 构造器: "
                + Arrays.toString(ProviderContext.class.getDeclaredConstructors()));
    }

    private static Method anyMethod(Class<?> mapperType) {
        Method[] methods = mapperType.getMethods();
        if (methods.length == 0) {
            throw new IllegalStateException("接口未声明任何方法: " + mapperType.getName());
        }
        return methods[0];
    }

    private static ProviderContext instantiate(Constructor<?> constructor, Object... args) {
        try {
            constructor.setAccessible(true);
            return (ProviderContext) constructor.newInstance(args);
        } catch (Exception e) {
            throw new IllegalStateException("构造 ProviderContext 失败: " + constructor, e);
        }
    }
}
