package com.demo.core;

import com.demo.web.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Specification of {@code BaseMapper.Util} and {@code BaseMapper.TableInfo}
 * (requirement cases U1 - U14).
 */
class BaseMapperUtilTest {

    private static Field field(Class<?> clazz, String name) {
        return Stream.of(BaseMapper.Util.getFields(clazz, null))
                .filter(f -> f.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no field " + name + " on " + clazz));
    }

    private static List<String> fieldNames(Field[] fields) {
        return Stream.of(fields).map(Field::getName).collect(Collectors.toList());
    }

    /** U1: first char upper case, separator inserted between words. */
    @Test
    void convertCamel_should_lowercase_first_char_and_prefix_underscore() {
        assertThat(BaseMapper.Util.convertCamel("UserInfo", '_')).isEqualTo("user_info");
    }

    /** U2: regular camel case field name. */
    @Test
    void camel2Underscore_should_join_camel_words_with_underscore() {
        assertThat(BaseMapper.Util.camel2Underscore("userId")).isEqualTo("user_id");
    }

    /** U3: every upper case char (after the first one) gets its own separator. */
    @Test
    void convertCamel_should_split_consecutive_uppercase() {
        assertThat(BaseMapper.Util.convertCamel("ID", '_')).isEqualTo("i_d");
    }

    /** U4: null, empty and blank strings are considered empty. */
    @Test
    void isEmpty_should_treat_null_and_blank_as_empty() {
        assertThat(BaseMapper.Util.isEmpty(null)).isTrue();
        assertThat(BaseMapper.Util.isEmpty("")).isTrue();
        assertThat(BaseMapper.Util.isEmpty("   ")).isTrue();
        assertThat(BaseMapper.Util.isEmpty("a")).isFalse();
    }

    /** U5: no @Column -> backticked, snake_cased field name. */
    @Test
    void columnName_should_wrap_field_in_backticks() {
        assertThat(BaseMapper.Util.columnName(field(User.class, "name"))).isEqualTo("`name`");
    }

    /** U6: @Column(name = ...) wins and is used verbatim (no backticks). */
    @Test
    void columnName_should_prefer_column_annotation_without_backticks() {
        assertThat(BaseMapper.Util.columnName(field(TestEntities.UserInfo.class, "userName")))
                .isEqualTo("custom_col");
    }

    /** U7: table name derived from the simple class name. */
    @Test
    void tableName_should_derive_from_simple_name() {
        assertThat(BaseMapper.Util.tableName(User.class)).isEqualTo("user");
    }

    /**
     * U8: known gap - {@code @Table(name = "other")} is ignored; the derived name is used.
     */
    @Test
    void tableName_should_ignore_table_annotation_for_now() {
        assertThat(BaseMapper.Util.tableName(TestEntities.UserInfo.class)).isEqualTo("user_info");
        assertThat(BaseMapper.Util.tableName(TestEntities.UserInfo.class)).isNotEqualTo("other");
    }

    /** U9: an @Id field becomes the primary key column, internally backticked. */
    @Test
    void primaryKeyColumn_should_use_id_annotation_with_backticks() {
        BaseMapper.TableInfo info = BaseMapper.Util.tableInfo(TestEntities.UserInfo.class);
        assertThat(info.getPrimaryKeyColumn()).isEqualTo("`uid`");
    }

    /**
     * U10: known gap - without @Id the default primary key is the bare "id" (no backticks),
     * while the same field as a column is "`id`". This asymmetry is locked as-is.
     */
    @Test
    void primaryKeyColumn_should_fall_back_to_bare_id() {
        BaseMapper.TableInfo info = BaseMapper.Util.tableInfo(User.class);
        assertThat(info.getPrimaryKeyColumn()).isEqualTo("id");
        assertThat(info.getColumns()[0]).isEqualTo("`id`");
    }

    /** U11: @Transient fields are excluded from fields, columns and select columns. */
    @Test
    void tableInfo_should_exclude_transient_fields() {
        BaseMapper.TableInfo info = BaseMapper.Util.tableInfo(TestEntities.UserInfo.class);
        assertThat(fieldNames(info.getFields())).doesNotContain("ignored");
        assertThat(Arrays.asList(info.getColumns())).doesNotContain("ignored", "`ignored`");
        assertThat(Arrays.asList(info.getSelectColumns())).noneMatch(c -> c.contains("ignored"));
    }

    /** U12: inherited fields are collected, Object fields are not (order: child first). */
    @Test
    void tableInfo_should_include_inherited_fields_and_skip_object() {
        BaseMapper.TableInfo info = BaseMapper.Util.tableInfo(TestEntities.Child.class);
        assertThat(fieldNames(info.getFields())).containsExactly("phone", "uid", "userName");
        assertThat(fieldNames(info.getFields())).doesNotContain("class", "wait", "notify");
    }

    /** U13: select column aliases the field name with backticks on both sides. */
    @Test
    void selectColumnName_should_alias_with_field_name() {
        assertThat(BaseMapper.Util.selectColumnName(field(User.class, "phone")))
                .isEqualTo("`phone` AS `phone`");
    }

    /** U14: full metadata assembly for the production entity. */
    @Test
    void tableInfo_should_assemble_user_metadata() {
        BaseMapper.TableInfo info = BaseMapper.Util.tableInfo(User.class);
        assertThat(info.getEntityClass()).isEqualTo(User.class);
        assertThat(info.getTableName()).isEqualTo("user");
        assertThat(info.getPrimaryKeyColumn()).isEqualTo("id");
        assertThat(info.getColumns()).containsExactly("`id`", "`name`", "`phone`");
        assertThat(info.getSelectColumns()).containsExactly(
                "`id` AS `id`", "`name` AS `name`", "`phone` AS `phone`");
    }
}
