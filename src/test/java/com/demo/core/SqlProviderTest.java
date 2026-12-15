package com.demo.core;

import com.demo.core.BaseMapper.SQL;
import com.demo.core.fixture.PlainMapper;
import com.demo.core.fixture.ProviderContextFactory;
import com.demo.core.fixture.RawMapper;
import com.demo.core.fixture.SampleEntity;
import com.demo.core.fixture.SampleEntityMapper;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static com.demo.core.fixture.SqlAssert.countOccurrences;
import static com.demo.core.fixture.SqlAssert.normalize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * R2：BaseMapper 全部 *SqlProvider 的 SQL 生成与泛型解析异常分支。
 */
class SqlProviderTest {

    @Test
    void insertSqlProviderGeneratesInsertWithAllColumnsAndParameters() {
        String sql = invoke(new BaseMapper.InsertSqlProvider(), new SampleEntity(), SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("INSERT INTO sample_entity");
        assertThat(sql).contains("`id`", "`name`", "`phone_number`", "custom_col", "`empty_column`");
        assertThat(sql).contains("#{id}", "#{name}", "#{phoneNumber}", "#{customCol}", "#{emptyColumn}");
        assertThat(countOccurrences(sql, "#{")).isEqualTo(5);
        assertThat(sql).doesNotContain("ignored");
    }

    @Test
    void batchInsertSqlProviderRepeatsValueGroupPerElement() {
        Map<String, Object> param = new HashMap<>();
        param.put("list", Arrays.asList(new SampleEntity(), new SampleEntity()));

        String sql = invoke(new BaseMapper.BatchInsertSqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("INSERT INTO sample_entity");
        assertThat(sql).contains("`phone_number`", "custom_col");
        // 2 个元素 * 5 个字段
        assertThat(countOccurrences(sql, "#{")).isEqualTo(10);
    }

    @Test
    void batchInsertSqlProviderWithEmptyListProducesNoValueGroup() {
        Map<String, Object> param = new HashMap<>();
        param.put("list", Collections.emptyList());

        String sql = invoke(new BaseMapper.BatchInsertSqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("INSERT INTO sample_entity");
        // 现状：空列表时不生成任何值组
        assertThat(countOccurrences(sql, "#{")).isZero();
    }

    @Test
    void updateSqlProviderSetsAllColumnsAndFiltersByPrimaryKey() {
        SampleEntity entity = new SampleEntity();
        entity.setName("n");

        String sql = invoke(new BaseMapper.UpdateSqlProvider(), entity, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("UPDATE sample_entity").contains("SET");
        assertThat(sql).contains("`name` = #{name}", "`phone_number` = #{phoneNumber}");
        assertThat(sql).doesNotContain("ignored");
        // 现状：默认主键为 "id"（不带反引号），与 `id` 列名不相等，因此 `id` 也会进入 SET
        assertThat(countOccurrences(sql, "#{")).isEqualTo(6);
        assertThat(sql).contains("WHERE");
        assertThat(sql).contains("id = #{id}");
    }

    @Test
    void updateSelectiveSqlProviderOnlySetsNonNullColumns() {
        SampleEntity entity = new SampleEntity();
        entity.setId("1");
        entity.setName("n");

        String sql = invoke(new BaseMapper.UpdateSelectiveSqlProvider(), entity, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("UPDATE sample_entity");
        assertThat(sql).contains("`id` = #{id}", "`name` = #{name}");
        assertThat(sql).doesNotContain("#{phoneNumber}", "#{customCol}", "#{emptyColumn}");
        assertThat(countOccurrences(sql, "#{")).isEqualTo(3);
    }

    @Test
    void updateSelectiveSqlProviderWithAllNullEntityHasEmptySetClause() {
        String sql = invoke(new BaseMapper.UpdateSelectiveSqlProvider(), new SampleEntity(), SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("UPDATE sample_entity");
        // 现状：全 null 实体不产生 SET 子句
        assertThat(sql).doesNotContain("SET");
        assertThat(sql).contains("id = #{id}");
    }

    @Test
    void deleteSqlProviderDeletesByPrimaryKey() {
        String sql = invoke(new BaseMapper.DeleteSqlProvider(), "1", SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("DELETE FROM sample_entity");
        assertThat(sql).contains("id = #{id}");
    }

    @Test
    void deleteByCriteriaSqlProviderBuildsConditionFromNonNullFields() {
        SampleEntity entity = new SampleEntity();
        entity.setName("n");

        String sql = invoke(new BaseMapper.DeleteByCriteriaSqlProvider(), entity, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("DELETE FROM sample_entity");
        assertThat(sql).contains("`name` = #{name}");
        assertThat(sql).doesNotContain("#{phoneNumber}");
    }

    @Test
    void deleteByCriteriaSqlProviderWithAllNullCriteriaHasNoWhereClause() {
        String sql = invoke(new BaseMapper.DeleteByCriteriaSqlProvider(), new SampleEntity(), SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("DELETE FROM sample_entity");
        // 现状：条件全 null 时不产生 WHERE
        assertThat(sql).doesNotContain("WHERE");
    }

    @Test
    void selectByIdSqlProviderSelectsAllColumnsByPrimaryKey() {
        String sql = invoke(new BaseMapper.SelectByIdSqlProvider(), "1", SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("SELECT").contains("FROM sample_entity");
        assertThat(sql).contains("`phone_number` AS `phoneNumber`", "custom_col AS `customCol`");
        assertThat(sql).contains("id = #{id}");
    }

    @Test
    void selectAllSqlProviderFallsBackToPrimaryKeyDescWhenOrderByIsNull() {
        String sql = invoke(new BaseMapper.SelectAllSqlProvider(), null, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("FROM sample_entity");
        assertThat(sql).contains("ORDER BY id DESC");
    }

    @Test
    void selectAllSqlProviderFallsBackToPrimaryKeyDescWhenOrderByIsEmpty() {
        String sql = invoke(new BaseMapper.SelectAllSqlProvider(), "", SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("ORDER BY id DESC");
    }

    @Test
    void selectAllSqlProviderUsesCustomOrderBy() {
        String sql = invoke(new BaseMapper.SelectAllSqlProvider(), "name ASC", SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("ORDER BY name ASC");
    }

    @Test
    void selectInSqlProviderGeneratesForeachWhenIdsPresent() {
        Map<String, Object> param = new HashMap<>();
        param.put("column", "name");
        param.put("array", new Serializable[]{"a", "b"});

        String sql = invoke(new BaseMapper.SelectInSqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("FROM sample_entity");
        assertThat(sql).contains("name IN");
        assertThat(sql)
                .contains("<foreach item='item' collection='array' open='(' separator=',' close=')'>#{item}</foreach>");
    }

    @Test
    void selectInSqlProviderFallsBackToAlwaysTrueWhenIdsNull() {
        Map<String, Object> param = new HashMap<>();
        param.put("column", "name");
        param.put("array", null);

        String sql = invoke(new BaseMapper.SelectInSqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("FROM sample_entity").contains("1=1");
        assertThat(sql).doesNotContain(" IN ");
    }

    @Test
    void selectInSqlProviderFallsBackToAlwaysTrueWhenIdsEmpty() {
        Map<String, Object> param = new HashMap<>();
        param.put("column", "name");
        param.put("array", new Serializable[0]);

        String sql = invoke(new BaseMapper.SelectInSqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("1=1");
        assertThat(sql).doesNotContain("<foreach");
    }

    @Test
    void selectByCriteriaSqlProviderBuildsWhereFromNonNullFields() {
        SampleEntity entity = new SampleEntity();
        entity.setName("n");

        String sql = invoke(new BaseMapper.SelectByCriteriaSqlProvider(), entity, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("FROM sample_entity").contains("`name` = #{name}");
        assertThat(sql).doesNotContain("#{phoneNumber}");
        assertThat(sql).contains("ORDER BY id DESC");
    }

    @Test
    void selectByCriteriaSqlProviderWithAllNullCriteriaHasEmptyWhereClause() {
        String sql = invoke(new BaseMapper.SelectByCriteriaSqlProvider(), new SampleEntity(), SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("FROM sample_entity").contains("ORDER BY id DESC");
        // 现状：条件全 null 时不产生 WHERE，但仍按主键倒序
        assertThat(sql).doesNotContain("WHERE");
    }

    @Test
    void selectBySqlProviderUsesProvidedSqlBuilder() {
        Function<SQL, SQL> sqlBuild = sql -> sql.SELECT("id,name").WHERE("name=#{name}");
        Map<String, Object> param = new HashMap<>();
        param.put("sqlBuild", sqlBuild);
        param.put("entity", new SampleEntity());

        String sql = invoke(new BaseMapper.SelectBySqlProvider(), param, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("SELECT id,name");
        assertThat(sql).contains("FROM sample_entity");
        assertThat(sql).contains("name=#{name}");
    }

    @Test
    void countByCriteriaSqlProviderGeneratesCountWithCondition() {
        SampleEntity entity = new SampleEntity();
        entity.setName("n");

        String sql = invoke(new BaseMapper.CountByCriteriaSqlProvider(), entity, SampleEntityMapper.class);

        assertScript(sql);
        assertThat(sql).contains("SELECT COUNT(*)");
        assertThat(sql).contains("FROM sample_entity");
        assertThat(sql).contains("`name` = #{name}");
        assertThat(sql).doesNotContain("#{phoneNumber}");
    }

    @Test
    void mapperWithoutBaseMapperFailsToResolveEntityType() {
        assertThatThrownBy(() -> new BaseMapper.InsertSqlProvider()
                .invoke(new SampleEntity(), ProviderContextFactory.create(PlainMapper.class)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("未找到BaseMapper的泛型类");
    }

    @Test
    void rawMapperWithoutTypeArgumentFailsToResolveEntityType() {
        assertThatThrownBy(() -> new BaseMapper.InsertSqlProvider()
                .invoke(new SampleEntity(), ProviderContextFactory.create(RawMapper.class)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("未找到BaseMapper的泛型类");
    }

    private String invoke(BaseMapper.AbstractSqlProviderSupport provider, Object criteria, Class<?> mapperType) {
        return normalize(provider.invoke(criteria, ProviderContextFactory.create(mapperType)));
    }

    private void assertScript(String sql) {
        assertThat(sql).startsWith("<script>").endsWith("</script>");
    }
}
