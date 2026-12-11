package com.zc.mybackcrud.shiro;

import org.apache.shiro.crypto.hash.SimpleHash;
import org.apache.shiro.lang.util.ByteSource;

import java.security.SecureRandom;
import java.util.HexFormat;

public class PasswordUtils {

    public static final String ALGORITHM = "SHA-256";
    public static final int ITERATIONS = 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    // 生成 16 字节（32 位十六进制）加密级随机盐
    public static String generateSalt() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    // 计算加盐多轮散列后的 64 位十六进制密文
    public static String hash(String rawPassword, String salt) {
        return new SimpleHash(ALGORITHM, rawPassword, ByteSource.Util.bytes(salt), ITERATIONS).toHex();
    }
}
