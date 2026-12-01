package io.oryxos.cli;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OryxOsCliTests {

    @Test
    void versionContainsProjectVersion() {
        String[] lines = new OryxOsCli.VersionProvider().getVersion();
        assertThat(lines[0]).startsWith("OryxOS ").doesNotContain("@").doesNotContain("unknown");
    }

    @Test
    void versionAndHelpExitZero() {
        assertThat(OryxOsCli.execute("--version")).isZero();
        assertThat(OryxOsCli.execute("--help")).isZero();
        assertThat(OryxOsCli.execute()).isZero();
    }

    @Test
    void unknownOptionExitsNonZero() {
        assertThat(OryxOsCli.execute("--no-such-option")).isNotZero();
    }
}
