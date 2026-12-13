plugins {
    java
    application
    pmd
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

val pmdCli = configurations.create("pmdCli")

dependencies {
    implementation(libs.google.api.client)
    implementation(libs.google.api.services.gmail)
    implementation(libs.google.oauth.client)
    implementation(libs.gson)
    implementation(libs.picocli)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)

    add(pmdCli.name, libs.pmd.cli)
    add(pmdCli.name, libs.pmd.java)
}

application {
    mainClass = "lettre.Lettre"
}

pmd {
    toolVersion = libs.versions.pmd.get()
    ruleSetFiles(files("config/pmd.xml"))
    isConsoleOutput = true
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.register<JavaExec>("cpd") {
    group = "verification"
    description = "Copy-paste detection (PMD CPD): duplicated token runs across src/. Fails the build on duplication; report at build/reports/cpd.txt."
    classpath = pmdCli
    mainClass = "net.sourceforge.pmd.cli.PmdCli"
    args("cpd", "--dir", "src", "--language", "java", "--minimum-tokens", "75",
            "--report-file", layout.buildDirectory.file("reports/cpd.txt").get().asFile.absolutePath)
}

tasks.named("check") {
    dependsOn("cpd")
}
