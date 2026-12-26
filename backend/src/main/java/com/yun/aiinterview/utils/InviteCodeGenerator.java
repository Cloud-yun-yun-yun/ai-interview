package com.yun.aiinterview.utils;

import java.security.SecureRandom;

/**
 * 邀请码生成与归一化。
 *
 * 码型选择：Crockford Base32（0-9 + A-Z，去掉 I / L / O / U 四个易混字符），
 * 默认 10 位 ≈ 32^10 种组合，配合有效期与兑换限流足够抗枚举。
 * 不用雪花号：19 位纯数字人工输入困难，且数值连续可被猜测邻近码。
 */
public final class InviteCodeGenerator {

    /** 展示与录入的分组长度，入库不存分隔符 */
    private static final int GROUP_SIZE = 4;

    /** 默认码长 */
    public static final int DEFAULT_LENGTH = 10;

    /** Crockford Base32 字符集，索引即数值 */
    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 分隔符与空白，归一化时直接丢弃 */
    private static final char SKIP = 0;
    /** 不在字符集内的字符 */
    private static final char INVALID = (char) -1;

    private InviteCodeGenerator() {
    }

    /** 生成一个默认长度的码（入库格式：大写、无分隔符） */
    public static String generate() {
        return generate(DEFAULT_LENGTH);
    }

    public static String generate(int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("邀请码长度必须大于 0");
        }
        char[] chars = new char[length];
        for (int i = 0; i < length; i++) {
            chars[i] = ALPHABET[RANDOM.nextInt(ALPHABET.length)];
        }
        return new String(chars);
    }

    /** 展示格式：每 4 位一组，如 7K3M-9QXA-B2 */
    public static String format(String code) {
        String normalized = normalize(code);
        if (normalized.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(normalized.length() + normalized.length() / GROUP_SIZE);
        for (int i = 0; i < normalized.length(); i++) {
            if (i > 0 && i % GROUP_SIZE == 0) {
                sb.append('-');
            }
            sb.append(normalized.charAt(i));
        }
        return sb.toString();
    }

    /**
     * 归一化用户输入：转大写、去掉空格与分隔符，并纠正形近字符
     * （O→0、I/L→1、U→V），保证"看得懂、输得对"。
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (char c : raw.toCharArray()) {
            char mapped = mapLookalike(Character.toUpperCase(c));
            if (mapped == SKIP || mapped == INVALID) {
                continue;
            }
            sb.append(mapped);
        }
        return sb.toString();
    }

    /** 是否是一个合法邀请码：归一化后长度正确，且不含字符集之外的字符 */
    public static boolean isValid(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        int length = 0;
        for (char c : code.toCharArray()) {
            char mapped = mapLookalike(Character.toUpperCase(c));
            if (mapped == INVALID) {
                return false;
            }
            if (mapped == SKIP) {
                continue;
            }
            length++;
        }
        return length == DEFAULT_LENGTH;
    }

    private static char mapLookalike(char c) {
        return switch (c) {
            case '-', ' ', '\t' -> SKIP;
            case 'O' -> '0';
            case 'I', 'L' -> '1';
            case 'U' -> 'V';
            default -> indexOf(c) >= 0 ? c : INVALID;
        };
    }

    private static int indexOf(char c) {
        for (int i = 0; i < ALPHABET.length; i++) {
            if (ALPHABET[i] == c) {
                return i;
            }
        }
        return -1;
    }
}