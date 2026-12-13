package com.demo.core;

import javax.persistence.Column;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Transient;

/**
 * Fixtures shared by the unit tests.
 *
 * <p>All fixtures are package-private nested classes so that they stay invisible outside
 * {@code com.demo.core}. They only exist to exercise metadata edge cases
 * ({@code @Table}, {@code @Id}, {@code @Column}, {@code @Transient}, inheritance).</p>
 */
final class TestEntities {

    private TestEntities() {
    }

    /**
     * Entity declaring every persistence annotation used by {@code BaseMapper.Util}.
     *
     * <p>Known gap locked by U8: {@code @Table(name = "other")} is ignored, the table name is
     * always derived from the simple class name ({@code user_info}).</p>
     */
    @Table(name = "other")
    static class UserInfo {

        @Id
        String uid;

        @Column(name = "custom_col")
        String userName;

        @Transient
        String ignored;
    }

    /**
     * Child entity used by U12 to prove inherited fields are collected and {@code Object}
     * fields are not. Field order is child-declared first, then parent-declared.
     */
    static class Child extends UserInfo {

        String phone;
    }

    /**
     * Entity implementing the write hook; {@code calls} is {@code @Transient} so it never
     * becomes a column.
     */
    static class Hook implements BaseMapper.Interceptor {

        String id;

        String name;

        @Transient
        int calls;

        @Override
        public void prePersist() {
            calls++;
        }
    }

    /**
     * Collapses whitespace and the space after a comma so SQL text can be compared
     * independently of the line breaks produced by {@code AbstractSQL}.
     */
    static String normalize(String sql) {
        if (sql == null) {
            return null;
        }
        return sql.replaceAll("\\s+", " ").replaceAll(",\\s*", ",").trim();
    }
}
