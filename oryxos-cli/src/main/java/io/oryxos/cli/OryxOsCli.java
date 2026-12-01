package io.oryxos.cli;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/**
 * OryxOS 命令行入口，整个 OryxOS 的 {@code main} 函数（技术方案 8.7）。
 *
 * <p>当前只提供 {@code --help} / {@code --version}；{@code init}、{@code chat}、{@code serve} 等子命令
 * 随各 user story 逐步注册。不需要 Spring 上下文的命令直接执行，需要 LLM 的命令再启动 Spring 上下文。
 */
@Command(
        name = "oryxos",
        mixinStandardHelpOptions = true,
        versionProvider = OryxOsCli.VersionProvider.class,
        description = "OryxOS：Java 原生、面向企业私有部署的 Agent OS")
public class OryxOsCli implements Runnable {

    @Spec
    CommandSpec spec;

    /** 不带子命令时打印帮助。 */
    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }

    public static void main(String[] args) {
        System.exit(execute(args));
    }

    /** 便于测试：执行命令并返回退出码，不调用 {@link System#exit}。 */
    static int execute(String... args) {
        return new CommandLine(new OryxOsCli()).execute(args);
    }

    /** 从构建时生成的 {@code META-INF/oryxos/version.properties} 读取版本信息。 */
    static class VersionProvider implements CommandLine.IVersionProvider {

        static final String RESOURCE = "/META-INF/oryxos/version.properties";

        @Override
        public String[] getVersion() {
            Properties props = new Properties();
            try (InputStream in = OryxOsCli.class.getResourceAsStream(RESOURCE)) {
                if (in != null) {
                    props.load(in);
                }
            } catch (IOException e) {
                throw new UncheckedIOException("读取版本信息失败: " + RESOURCE, e);
            }
            return new String[] {
                "OryxOS " + props.getProperty("oryxos.version", "unknown"),
                "Build time: " + props.getProperty("oryxos.build-time", "unknown"),
                "Java: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")",
                "OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                        + " " + System.getProperty("os.arch")
            };
        }
    }
}
