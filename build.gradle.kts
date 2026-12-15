plugins {
    java
    jacoco
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    id("com.google.cloud.tools.jib") version "3.5.5"
    id("com.diffplug.spotless") version "8.12.0"
}

group = "com.platform"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencyManagement {
    imports {
        mavenBom("io.awspring.cloud:spring-cloud-aws-dependencies:4.3.0-M1")
        mavenBom("software.amazon.awssdk:bom:2.60.0")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("io.awspring.cloud:spring-cloud-aws-starter-sqs")
    implementation("io.awspring.cloud:spring-cloud-aws-starter-dynamodb")
    implementation("software.amazon.awssdk:sesv2")
    implementation("io.github.resilience4j:resilience4j-retry:2.4.0")
    implementation("io.github.resilience4j:resilience4j-circuitbreaker:2.4.0")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

jib {
    from {
        image = "eclipse-temurin:21-jre"
    }
    to {
        image = "notification"
    }
}

testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter()
        }

        register<JvmTestSuite>("integrationTest") {
            useJUnitJupiter()
            dependencies {
                implementation(project())
                implementation("org.springframework.boot:spring-boot-starter-test")
                implementation("org.springframework.boot:spring-boot-starter-webmvc-test")
                implementation("org.testcontainers:testcontainers")
                implementation("org.awaitility:awaitility")
                implementation("org.springframework.boot:spring-boot-micrometer-tracing-test")
                implementation("software.amazon.awssdk:sns")
            }
            targets {
                all {
                    testTask.configure {
                        shouldRunAfter(tasks.test)
                    }
                }
            }
        }
    }
}

configurations {
    named("integrationTestImplementation") {
        extendsFrom(configurations.implementation.get())
    }
    named("integrationTestRuntimeOnly") {
        extendsFrom(configurations.runtimeOnly.get())
    }
}

tasks.named("check") {
    dependsOn(testing.suites.named("integrationTest"))
}

spotless {
    java {
        target("src/**/*.java")
        eclipse().configFile("config/eclipse-formatter.xml")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

jacoco {
    toolVersion = "0.8.14"
}

val coverageExcludes = listOf(
    "com/platform/notification/NotificationApplication*",
    "com/platform/notification/config/**/*Properties*",
)

val coverageClasses = files(sourceSets.main.map { main -> main.output.classesDirs.map { fileTree(it) { exclude(coverageExcludes) } } })
    .builtBy(tasks.classes)
val coverageExecutionData = fileTree(layout.buildDirectory.dir("jacoco")) { include("*.exec") }

val checkCoverageInputs by tasks.registering {
    dependsOn(tasks.classes)
    mustRunAfter(tasks.test, tasks.named("integrationTest"))
    doLast {
        check(!coverageClasses.isEmpty) { "No compiled classes to measure coverage for" }
        check(coverageExecutionData.files.any { it.length() > 0 }) {
            "No JaCoCo execution data (*.exec) found in build/jacoco"
        }
    }
}

tasks.jacocoTestReport {
    dependsOn(checkCoverageInputs)
    classDirectories.setFrom(coverageClasses)
    executionData.setFrom(coverageExecutionData)
    mustRunAfter(tasks.test, tasks.named("integrationTest"))
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(checkCoverageInputs)
    classDirectories.setFrom(coverageClasses)
    executionData.setFrom(coverageExecutionData)
    mustRunAfter(tasks.test, tasks.named("integrationTest"))
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.95".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn(tasks.jacocoTestReport, tasks.jacocoTestCoverageVerification)
}
