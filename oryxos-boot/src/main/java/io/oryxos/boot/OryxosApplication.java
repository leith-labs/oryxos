package io.oryxos.boot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OryxOS 启动类。
 *
 * <p>扫描 {@code io.oryxos} 下所有模块的组件。核心阶段后续由 Picocli（oryxos-cli）作为统一命令入口，
 * {@code oryxos serve} 再拉起 Web Service。
 */
@SpringBootApplication(scanBasePackages = "io.oryxos")
public class OryxosApplication {

    public static void main(String[] args) throws IOException {
        // SQLite 不会自动创建父目录，启动前确保工作区存在
        Files.createDirectories(Path.of(System.getProperty("oryxos.home",
                System.getenv().getOrDefault("ORYXOS_HOME", ".oryxos"))));
        SpringApplication.run(OryxosApplication.class, args);
    }
}
