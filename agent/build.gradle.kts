plugins {
    java
}

group = "ru.rpclient"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    // ASM нужен для будущих патчей байткода клиента.
    implementation("org.ow2.asm:asm:9.7.1")
    implementation("org.ow2.asm:asm-commons:9.7.1")
    implementation("org.ow2.asm:asm-tree:9.7.1")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(17)
}

tasks.jar {
    archiveBaseName.set("rpclient-agent")
    archiveVersion.set("")
    manifest {
        attributes(
            "Premain-Class" to "ru.rpclient.agent.RPClientAgent",
            "Agent-Class" to "ru.rpclient.agent.RPClientAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true",
            "Implementation-Title" to "RPClient Agent",
            "Implementation-Version" to project.version.toString(),
        )
    }
    // Фат-джар: упаковываем ASM внутрь агента, чтобы ему не нужен был classpath.
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    }) {
        exclude(
            "META-INF/*.SF",
            "META-INF/*.DSA",
            "META-INF/*.RSA",
            "META-INF/MANIFEST.MF",
            "module-info.class",
            "META-INF/versions/**/module-info.class",
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
