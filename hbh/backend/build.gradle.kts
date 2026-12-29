plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.serialization") version "2.2.21"
    application
}

val ktor = "3.3.5"

dependencies {
    implementation("io.ktor:ktor-server-netty:$ktor")
    implementation("io.ktor:ktor-server-content-negotiation:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktor")
    implementation("io.ktor:ktor-server-auth-jwt:$ktor")
    implementation("io.ktor:ktor-server-status-pages:$ktor")
    implementation("io.ktor:ktor-server-rate-limit:$ktor")
    implementation("io.ktor:ktor-server-default-headers:$ktor")
    implementation("io.ktor:ktor-server-forwarded-header:$ktor")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.flywaydb:flyway-core:11.20.3")
    implementation("org.flywaydb:flyway-database-postgresql:11.20.3")
    implementation("org.postgresql:postgresql:42.7.15")
    implementation("at.favre.lib:bcrypt:0.10.2")
    implementation("ch.qos.logback:logback-classic:1.5.21")
    implementation("com.anthropic:anthropic-java:3.27.0")
    implementation("org.eclipse.angus:jakarta.mail:2.0.5")
    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host:$ktor")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}

// Les règles pédagogiques et les contrats d'API sont compilés depuis les mêmes sources que l'application Android.
sourceSets.main { kotlin.srcDir("../android/core/domain/src/main/kotlin") }

kotlin { jvmToolchain(21) }
application { mainClass = "com.hbh.server.AppKt" }
tasks.test { useJUnitPlatform() }
