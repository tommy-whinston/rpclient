import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    java
    id("com.gradleup.shadow") version "8.3.5"
}

group = "ru.rpclient"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    // ASM нужен для патчей байткода клиента. В итоговом jar он будет перемещён
    // в ru.rpclient.agent.libs.asm, чтобы не конфликтовать с ASM внутри Fabric Loader.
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

// Обычный jar не нужен — собираем только fat-jar через shadowJar.
tasks.jar {
    enabled = false
}

tasks.named<ShadowJar>("shadowJar") {
    archiveBaseName.set("rpclient-agent")
    archiveVersion.set("")
    archiveClassifier.set("")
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
    relocate("org.objectweb.asm", "ru.rpclient.agent.libs.asm")
    exclude(
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA",
        "META-INF/MANIFEST.MF",
        "module-info.class",
        "META-INF/versions/**/module-info.class",
    )
    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.named("shadowJar"))
}
