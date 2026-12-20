package net.blueva.lua;

import net.blueva.foundation.dependencies.Dependencies;
import net.blueva.foundation.dependencies.Dependencies.RuntimeDependency;

import java.util.List;

/** What is downloaded at startup, transitive libraries included. A test keeps it in step with the build. */
final class RuntimeLibraries {
    private static final String BLUEVA = "https://repo.blueva.net/releases";
    private static final String KOTLIN = "2.5.0";
    private static final String LUAK = "26.14";
    private static final String FOUNDATION = "26.50";
    private static final String ADVENTURE = "4.26.1";
    private static final String EXAMINATION = "1.3.0";

    private RuntimeLibraries() {
    }

    static List<RuntimeDependency> all() {
        return Dependencies.list(
                central("org.jetbrains.kotlin", "kotlin-stdlib", KOTLIN),
                blueva("net.blueva", "luak-core-jvm", LUAK),
                blueva("net.blueva", "luak-jvm", LUAK),
                blueva("net.blueva.foundation", "BlueFoundation-Common", FOUNDATION),
                blueva("net.blueva.foundation", "BlueFoundation", FOUNDATION),
                central("net.kyori", "adventure-api", ADVENTURE),
                central("net.kyori", "adventure-key", ADVENTURE),
                central("net.kyori", "adventure-text-minimessage", ADVENTURE),
                central("net.kyori", "adventure-text-serializer-commons", ADVENTURE),
                central("net.kyori", "adventure-text-serializer-gson", ADVENTURE),
                central("net.kyori", "adventure-text-serializer-json", ADVENTURE),
                central("net.kyori", "adventure-text-serializer-legacy", ADVENTURE),
                central("net.kyori", "adventure-text-serializer-plain", ADVENTURE),
                central("net.kyori", "examination-api", EXAMINATION),
                central("net.kyori", "examination-string", EXAMINATION),
                central("net.kyori", "option", "1.1.0"));
    }

    private static RuntimeDependency central(String group, String artifact, String version) {
        return Dependencies.mavenCentral(group, artifact, version);
    }

    private static RuntimeDependency blueva(String group, String artifact, String version) {
        return Dependencies.of(group, artifact, version, BLUEVA);
    }
}
