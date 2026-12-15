package com.demo.core.fixture;

/**
 * SQL 文本断言辅助：统一空白规范化与片段计数，避免脆弱的整串精确匹配。
 */
public final class SqlAssert {

    private SqlAssert() {
    }

    /**
     * 将连续空白（含换行）压缩为单个空格并去除首尾空白。
     */
    public static String normalize(String sql) {
        if (sql == null) {
            return null;
        }
        return sql.replaceAll("\\s+", " ").trim();
    }

    /**
     * 统计 token 在 text 中出现的次数（不重叠）。
     */
    public static int countOccurrences(String text, String token) {
        if (text == null || token == null || token.isEmpty()) {
            return 0;
        }
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }
}
