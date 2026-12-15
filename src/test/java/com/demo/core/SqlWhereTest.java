package com.demo.core;

import com.demo.core.fixture.SqlAssert;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R4：{@link BaseMapper.SQL#WHERE(boolean, String)} 扩展。
 */
class SqlWhereTest {

    @Test
    void whereWithTrueConditionAppendsCondition() {
        String raw = new BaseMapper.SQL()
                .SELECT("*")
                .FROM("t_user")
                .WHERE(true, "name=#{name}")
                .toString();
        String sql = SqlAssert.normalize(raw);

        assertThat(sql).contains("SELECT *").contains("FROM t_user");
        assertThat(sql).contains("WHERE");
        assertThat(sql).contains("name=#{name}");
    }

    @Test
    void whereWithFalseConditionLeavesSqlUntouched() {
        String raw = new BaseMapper.SQL()
                .SELECT("*")
                .FROM("t_user")
                .WHERE(false, "name=#{name}")
                .toString();
        String sql = SqlAssert.normalize(raw);

        assertThat(sql).contains("SELECT *").contains("FROM t_user");
        assertThat(sql).doesNotContain("WHERE");
        assertThat(sql).doesNotContain("name=#{name}");
    }
}
