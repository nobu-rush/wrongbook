package com.zry.wrongbook.util;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 控制台编码工具。
 *
 * <p>Windows 的 PowerShell / cmd 可能使用 GBK（代码页 936），也可能被切成
 * UTF-8（代码页 65001）。如果 Java 输出用 UTF-8、终端却按 GBK 解码，中文就会
 * 变成“璇峰厓...”这种乱码。</p>
 *
 * <p>这里让 {@code System.out} / {@code System.err} 与 Java 探测到的
 * {@code stdin.encoding} 保持一致：936 用 GBK，65001 用 UTF-8。输入也使用
 * 同一种编码，避免“输入一种、输出另一种”。也可以用 JVM 参数
 * {@code -Dwrongbook.console.encoding=UTF-8} 手动指定。</p>
 */
public final class ConsoleEncoding {

    private static final Charset CHARSET = detectCharset();

    private ConsoleEncoding() {
    }

    /** 当前控制台应使用的字符集。 */
    public static Charset charset() {
        return CHARSET;
    }

    /**
     * 把标准输出 / 标准错误换成与控制台一致的编码。
     *
     * <p>用 {@link FileDescriptor#out} 而不是原来的 {@code System.out}，
     * 避免把旧的 PrintStream 又包一层。</p>
     */
    public static void configureStreams() {
        System.setOut(new PrintStream(
                new FileOutputStream(FileDescriptor.out), true, CHARSET));
        System.setErr(new PrintStream(
                new FileOutputStream(FileDescriptor.err), true, CHARSET));
    }

    private static Charset detectCharset() {
        String override = System.getProperty("wrongbook.console.encoding");
        if (override != null && !override.isBlank()) {
            return Charset.forName(override.trim());
        }

        String osName = System.getProperty("os.name", "");
        if (!osName.toLowerCase().contains("windows")) {
            return StandardCharsets.UTF_8;
        }

        // Java 启动时会把控制台输入编码写进 stdin.encoding：
        // 代码页 65001 -> UTF-8，代码页 936 -> ms936/GBK。
        String inputEncoding = System.getProperty("stdin.encoding");
        if (isUtf8(inputEncoding)) {
            return StandardCharsets.UTF_8;
        }

        // CP936 或其它 Windows 代码页：使用 Java 识别到的本地编码
        String nativeEncoding = System.getProperty("native.encoding");
        if (nativeEncoding != null && !nativeEncoding.isBlank()) {
            try {
                return Charset.forName(nativeEncoding);
            } catch (RuntimeException ignored) {
                // 编码名不被支持时继续走默认值
            }
        }
        return Charset.defaultCharset();
    }

    private static boolean isUtf8(String encoding) {
        return encoding != null
                && (encoding.equalsIgnoreCase("UTF-8")
                || encoding.equalsIgnoreCase("UTF8"));
    }
}
