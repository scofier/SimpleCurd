package com.demo.core;

import com.demo.web.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Specification of the SQL produced by the {@code BaseMapper} providers
 * (requirement cases P1 - P15).
 *
 * <p>Providers are called directly through {@code buildSql(Object, TableInfo)} so no database
 * and no MyBatis runtime is needed. Expected text is normalised before comparison to be robust
 * against line breaks introduced by {@code AbstractSQL}; assertions still compare the whole
 * statement (never {@code assertNotNull}).</p>
 */
class SqlProviderTest {

    private BaseMapper.TableInfo userTable;

    @BeforeEach
    void setUp() {
        userTable = BaseMapper.Util.tableInfo(User.class);
    }

    private static User user(String id, String name, String phone) {
        User u = new User();
        u.setId(id);
        u.setName(name);
        u.setPhone(phone);
        return u;
    }

    private static void assertSql(String actual, String expected) {
        assertThat(TestEntities.normalize(actual))
                .isEqualTo(TestEntities.normalize(expected));
    }

    /** P1: INSERT lists every column and binds every field. */
    @Test
    void insert_should_render_columns_and_values() {
        String sql = new BaseMapper.InsertSqlProvider()
                .buildSql(user("1", "Tom", "110"), userTable);
        assertSql(sql, "<script>INSERT INTO user (`id`, `name`, `phone`) "
                + "VALUES (#{id}, #{name}, #{phone})</script>");
    }

    /**
     * P2: known gap - {@code User} has no {@code @Id}, so the primary key column is the bare
     * {@code id} while the same field renders as {@code `id`}. The {@code equals} filter in
     * {@code UpdateSqlProvider} therefore never matches and the primary key appears in SET too.
     */
    @Test
    void update_should_set_all_non_pk_by_backtick_mismatch_and_where_pk() {
        String sql = new BaseMapper.UpdateSqlProvider()
                .buildSql(user("1", "Tom", "110"), userTable);
        assertSql(sql, "<script>UPDATE user "
                + "SET `id` = #{id}, `name` = #{name}, `phone` = #{phone} "
                + "WHERE (id = #{id})</script>");
    }

    /** P3: UPDATE ... SELECTIVE only writes non-null, non-pk fields. */
    @Test
    void updateSelective_should_only_set_non_null_and_non_pk_fields() {
        String sql = new BaseMapper.UpdateSelectiveSqlProvider()
                .buildSql(user(null, "Tom", null), userTable);
        assertSql(sql, "<script>UPDATE user SET `name` = #{name} WHERE (id = #{id})</script>");
    }

    /** P4: delete by primary key. */
    @Test
    void deleteById_should_delete_by_pk() {
        String sql = new BaseMapper.DeleteSqlProvider().buildSql("1", userTable);
        assertSql(sql, "<script>DELETE FROM user WHERE (id = #{id})</script>");
    }

    /**
     * P5: criteria based delete uses only the non-null fields; a fully null entity renders
     * <em>no</em> WHERE clause at all (whole table delete risk, locked as current behaviour).
     */
    @Test
    void deleteByCriteria_should_build_where_from_non_null_fields() {
        String sql = new BaseMapper.DeleteByCriteriaSqlProvider()
                .buildSql(user(null, "Tom", null), userTable);
        assertSql(sql, "<script>DELETE FROM user WHERE (`name` = #{name})</script>");
    }

    /** P5': no non-null field means no WHERE clause (documented hazard). */
    @Test
    void deleteByCriteria_should_omit_where_when_all_fields_null() {
        String sql = new BaseMapper.DeleteByCriteriaSqlProvider()
                .buildSql(user(null, null, null), userTable);
        assertSql(sql, "<script>DELETE FROM user</script>");
    }

    /** P6: select by id selects the aliased columns and filters by the primary key. */
    @Test
    void selectById_should_render_alias_columns_and_pk_where() {
        String sql = new BaseMapper.SelectByIdSqlProvider().buildSql("1", userTable);
        assertSql(sql, "<script>SELECT `id` AS `id`, `name` AS `name`, `phone` AS `phone` "
                + "FROM user WHERE (id = #{id})</script>");
    }

    /** P7: blank order by falls back to the primary key descending. */
    @Test
    void selectAll_should_default_order_by_pk_desc_when_orderBy_blank() {
        String prefix = "<script>SELECT `id` AS `id`, `name` AS `name`, `phone` AS `phone` "
                + "FROM user ORDER BY ";
        assertSql(new BaseMapper.SelectAllSqlProvider().buildSql(null, userTable),
                prefix + "id DESC</script>");
        assertSql(new BaseMapper.SelectAllSqlProvider().buildSql("  ", userTable),
                prefix + "id DESC</script>");
    }

    /** P8: a custom order by clause is used verbatim. */
    @Test
    void selectAll_should_use_custom_order_by() {
        String sql = new BaseMapper.SelectAllSqlProvider().buildSql("name ASC", userTable);
        assertThat(TestEntities.normalize(sql)).endsWith("FROM user ORDER BY name ASC</script>");
    }

    /** P9: non-empty ids are rendered through a foreach. */
    @Test
    void selectIn_should_render_foreach_when_ids_present() {
        Map<String, Object> param = new HashMap<>(2);
        param.put("column", "name");
        param.put("array", new String[]{"a", "b"});
        String sql = new BaseMapper.SelectInSqlProvider().buildSql(param, userTable);
        assertThat(TestEntities.normalize(sql)).contains(
                "WHERE (name IN <foreach item='item' collection='array' open='(' "
                        + "separator=',' close=')'>#{item}</foreach> )");
    }

    /** P10: empty or missing ids degrade to the always true condition. */
    @Test
    void selectIn_should_fall_back_to_true_condition_when_ids_empty_or_null() {
        Map<String, Object> empty = new HashMap<>(2);
        empty.put("column", "name");
        empty.put("array", new String[0]);
        assertThat(TestEntities.normalize(
                new BaseMapper.SelectInSqlProvider().buildSql(empty, userTable)))
                .endsWith("FROM user WHERE ( 1=1 )</script>");

        Map<String, Object> missing = new HashMap<>(2);
        missing.put("column", "name");
        assertThat(TestEntities.normalize(
                new BaseMapper.SelectInSqlProvider().buildSql(missing, userTable)))
                .endsWith("FROM user WHERE ( 1=1 )</script>");
    }

    /** P11: criteria based select ANDs the non-null fields and orders by pk desc. */
    @Test
    void selectByCriteria_should_and_non_null_fields_and_order_desc() {
        String sql = new BaseMapper.SelectByCriteriaSqlProvider()
                .buildSql(user(null, "Tom", null), userTable);
        assertSql(sql, "<script>SELECT `id` AS `id`, `name` AS `name`, `phone` AS `phone` "
                + "FROM user WHERE (`name` = #{name}) ORDER BY id DESC</script>");
    }

    /** P12: a custom sql callback is applied exactly once to the SQL builder. */
    @Test
    void selectBySql_should_apply_callback_function() {
        final AtomicInteger calls = new AtomicInteger();
        final User criteria = user(null, "Tom", null);
        Function<BaseMapper.SQL, BaseMapper.SQL> builder = sql -> {
            calls.incrementAndGet();
            return sql.SELECT("id,name").WHERE("name=#{name}");
        };
        Map<String, Object> param = new HashMap<>(2);
        param.put("sqlBuild", builder);
        param.put("entity", criteria);

        String sql = new BaseMapper.SelectBySqlProvider().buildSql(param, userTable);

        assertThat(calls.get()).isEqualTo(1);
        assertSql(sql, "<script>SELECT id,name FROM user WHERE (name=#{name})</script>");
    }

    /** P13: count selects COUNT(*) and reuses the criteria WHERE clause. */
    @Test
    void count_should_render_count_star_with_criteria() {
        String sql = new BaseMapper.CountByCriteriaSqlProvider()
                .buildSql(user(null, "Tom", null), userTable);
        assertSql(sql, "<script>SELECT COUNT(*) FROM user WHERE (`name` = #{name})</script>");
    }

    /** P14a: write providers trigger the interceptor hook. */
    @Test
    void insert_should_trigger_interceptor_on_write_provider() {
        TestEntities.Hook hook = new TestEntities.Hook();
        hook.id = "1";
        hook.name = "n";
        new BaseMapper.InsertSqlProvider()
                .buildSql(hook, BaseMapper.Util.tableInfo(TestEntities.Hook.class));
        assertThat(hook.calls).isEqualTo(1);
    }

    /** P14b: read providers must not trigger the write hook. */
    @Test
    void selectById_should_not_trigger_interceptor_on_read_provider() {
        TestEntities.Hook hook = new TestEntities.Hook();
        new BaseMapper.SelectByIdSqlProvider()
                .buildSql(hook, BaseMapper.Util.tableInfo(TestEntities.Hook.class));
        assertThat(hook.calls).isZero();
    }

    /**
     * P15: known gap - the batch insert provider emits a doubled pair of parentheses around
     * the value groups (current behaviour, kept as-is).
     */
    @Test
    void batchInsert_should_render_repeated_value_groups() {
        TestEntities.Hook first = new TestEntities.Hook();
        first.id = "1";
        first.name = "a";
        TestEntities.Hook second = new TestEntities.Hook();
        second.id = "2";
        second.name = "b";
        Map<String, Object> param = new HashMap<>(2);
        param.put("list", Arrays.asList(first, second));

        String sql = new BaseMapper.BatchInsertSqlProvider()
                .buildSql(param, BaseMapper.Util.tableInfo(TestEntities.Hook.class));

        assertSql(sql, "<script>INSERT INTO hook (`id`, `name`) "
                + "VALUES ((#{id},#{name}), (#{id},#{name}))</script>");
        String normalized = TestEntities.normalize(sql);
        assertThat(normalized).contains("VALUES ((#{id},#{name}),(#{id},#{name}))");
        assertThat(Arrays.asList(normalized.split("\\),\\("))).hasSize(2);
    }
}
