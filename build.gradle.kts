plugins {
    java
    id("org.springframework.boot") version "4.2.1"
}

group = "stream.happyhobo"
version = "0.0.1-SNAPSHOT"
description = "MCP server for the Firefly III Data Importer"

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.2.1"))
    implementation(platform("org.springframework.ai:spring-ai-bom:2.1.1"))

    implementation("org.springframework.ai:spring-ai-starter-mcp-server-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")

    annotationProcessor(platform("org.springframework.boot:spring-boot-dependencies:4.2.1"))
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.release = 25
}

tasks.withType<Test> {
    useJUnitPlatform()
}

tasks.bootJar {
    archiveFileName = "app.jar"
}
