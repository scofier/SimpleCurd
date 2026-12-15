package com.demo.core;

import com.demo.core.BaseMapper.TableInfo;
import com.demo.core.BaseMapper.Util;
import com.demo.core.fixture.ChildEntity;
import com.demo.core.fixture.IdEntity;
import com.demo.core.fixture.MultiIdEntity;
import com.demo.core.fixture.SampleEntity;
import com.demo.core.fixture.TableAnnotatedEntity;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R1：{@link BaseMapper.Util} 静态工具与 {@link TableInfo} 装配。
 */
class BaseMapperUtilTest {

    @Test
    void camel2UnderscoreConvertsCamelCase() {
        assertThat(Util.camel2Underscore("UserInfo")).isEqualTo("user_info");
        assertThat(Util.camel2Underscore("User")).isEqualTo("user");
        // 连续大写字母每个都插入分隔符，为当前实现现状
        assertThat(Util.camel2Underscore("userID")).isEqualTo("user_i_d");
    }

    @Test
    void convertCamelSupportsCustomSeparator() {
        assertThat(Util.convertCamel("UserInfo", '-')).isEqualTo("user-info");
        assertThat(Util.convertCamel("User", '-')).isEqualTo("user");
    }

    @Test
    void camel2UnderscoreKeepsNullAndEmptyString() {
        assertThat(Util.camel2Underscore(null)).isNull();
        assertThat(Util.camel2Underscore("")).isEqualTo("");
        assertThat(Util.camel2Underscore("   ")).isEqualTo("   ");
    }

    @Test
    void isEmptyTreatsNullEmptyAndBlankAsEmpty() {
        assertThat(Util.isEmpty(null)).isTrue();
        assertThat(Util.isEmpty("")).isTrue();
        assertThat(Util.isEmpty("   ")).isTrue();
        assertThat(Util.isEmpty("a")).isFalse();
    }

    @Test
    void columnNameWrapsUnderscoreColumnWithBacktick() throws Exception {
        Field field = SampleEntity.class.getDeclaredField("phoneNumber");
        assertThat(Util.columnName(field)).isEqualTo("`phone_number`");
    }

    @Test
    void columnNamePrefersColumnAnnotationName() throws Exception {
        Field field = SampleEntity.class.getDeclaredField("customCol");
        assertThat(Util.columnName(field)).isEqualTo("custom_col");
    }

    @Test
    void columnNameFallsBackToBacktickWhenColumnNameIsEmpty() throws Exception {
        Field field = SampleEntity.class.getDeclaredField("emptyColumn");
        assertThat(Util.columnName(field)).isEqualTo("`empty_column`");
    }

    @Test
    void selectColumnNameBuildsAlias() throws Exception {
        Field field = SampleEntity.class.getDeclaredField("phoneNumber");
        assertThat(Util.selectColumnName(field)).isEqualTo("`phone_number` AS `phoneNumber`");
    }

    @Test
    void tableNameUsesSimpleNameCamelToUnderscore() {
        assertThat(Util.tableName(SampleEntity.class)).isEqualTo("sample_entity");
        assertThat(Util.tableName(ChildEntity.class)).isEqualTo("child_entity");
    }

    @Test
    void tableNameIgnoresTableAnnotation() {
        // 现状：@Table(name = "t_custom") 未参与表名计算
        assertThat(Util.tableName(TableAnnotatedEntity.class)).isEqualTo("table_annotated_entity");
    }

    @Test
    void primaryKeyColumnDefaultsToIdWhenNoIdAnnotation() {
        Field[] fields = Util.getFields(SampleEntity.class, null);
        assertThat(Util.primaryKeyColumn(fields, "id")).isEqualTo("id");
    }

    @Test
    void primaryKeyColumnUsesIdAnnotatedFieldColumnName() {
        Field[] fields = Util.getFields(IdEntity.class, null);
        // 现状：@Id 分支返回的是带反引号的 columnName
        assertThat(Util.primaryKeyColumn(fields, "id")).isEqualTo("`pk`");
    }

    @Test
    void primaryKeyColumnTakesFirstIdAnnotatedFieldOfGivenFields() throws Exception {
        Field first = MultiIdEntity.class.getDeclaredField("firstId");
        Field second = MultiIdEntity.class.getDeclaredField("secondId");

        assertThat(Util.primaryKeyColumn(new Field[]{second, first}, "id")).isEqualTo("`second_id`");
        assertThat(Util.primaryKeyColumn(new Field[]{first, second}, "id")).isEqualTo("`first_id`");
    }

    @Test
    void excludeNoColumnFieldFiltersTransientFields() {
        Field[] all = Util.getFields(SampleEntity.class, null);
        assertThat(all).hasSize(6);

        Field[] kept = Util.excludeNoColumnField(all);
        assertThat(kept).hasSize(5);
        assertThat(names(kept)).containsExactlyInAnyOrder("id", "name", "phoneNumber", "customCol", "emptyColumn");
    }

    @Test
    void getFieldsCollectsSuperclassFieldsAndStopsAtObject() {
        Field[] fields = Util.getFields(ChildEntity.class, null);
        assertThat(names(fields)).containsExactlyInAnyOrder("childField", "parentField");
    }

    @Test
    void getFieldsAppliesFieldFilter() {
        Field[] filtered = Util.getFields(ChildEntity.class, field -> field.getName().startsWith("parent"));
        assertThat(names(filtered)).containsExactly("parentField");
    }

    @Test
    void valueReturnsNullForNullBean() throws Exception {
        Field nameField = SampleEntity.class.getDeclaredField("name");
        assertThat(Util.value(null, nameField)).isNull();
    }

    @Test
    void valueReadsPrivateFieldRepeatedly() throws Exception {
        Field nameField = SampleEntity.class.getDeclaredField("name");
        SampleEntity entity = new SampleEntity();
        entity.setName("doraemon");

        assertThat(Util.value(entity, nameField)).isEqualTo("doraemon");
        // finally 中 setAccessible(false) 后再次读取仍应成功
        assertThat(Util.value(entity, nameField)).isEqualTo("doraemon");
    }

    @Test
    void tableInfoAssemblesAllParts() {
        TableInfo info = Util.tableInfo(SampleEntity.class);

        assertThat(info.getEntityClass()).isEqualTo(SampleEntity.class);
        assertThat(info.getTableName()).isEqualTo("sample_entity");
        assertThat(info.getPrimaryKeyColumn()).isEqualTo("id");
        assertThat(info.getFields()).hasSize(5);
        assertThat(names(info.getFields()))
                .containsExactlyInAnyOrder("id", "name", "phoneNumber", "customCol", "emptyColumn");
        assertThat(info.getColumns())
                .hasSize(5)
                .contains("`id`", "`name`", "`phone_number`", "custom_col", "`empty_column`");
        assertThat(info.getSelectColumns())
                .hasSize(5)
                .contains("`id` AS `id`", "`phone_number` AS `phoneNumber`", "custom_col AS `customCol`");
    }

    private List<String> names(Field[] fields) {
        return Stream.of(fields).map(Field::getName).collect(Collectors.toList());
    }
}
