plugins {
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

val archunitVersion = "1.4.2"
val wiremockVersion = "3.13.2"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-data-r2dbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    runtimeOnly("io.r2dbc:r2dbc-h2")
    runtimeOnly("io.r2dbc:r2dbc-pool")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
    testImplementation("io.projectreactor:reactor-test")
    testImplementation("com.tngtech.archunit:archunit-junit5:$archunitVersion")
    testImplementation("org.wiremock:wiremock-standalone:$wiremockVersion")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val exclusionesCobertura = listOf(
    "co/andina/siniestros/SiniestrosApplication*"
)

tasks.named<JacocoReport>("jacocoTestReport") {
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(exclusionesCobertura) } }))
}

tasks.named<JacocoCoverageVerification>("jacocoTestCoverageVerification") {
    dependsOn("test")
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(exclusionesCobertura) } }))
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.90".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn("jacocoTestCoverageVerification")
}

val claveCifradoSoloDesarrollo = "Ki6VwwRC62eJ0e0CiuKh3dLvTct0wcUqOX5Fuy7Gpj0="
val secretoTesoreriaSoloDesarrollo = "secreto-solo-desarrollo"

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    systemProperty("spring.profiles.active", "local")
    environment("SINIESTROS_CLAVE_CIFRADO", System.getenv("SINIESTROS_CLAVE_CIFRADO") ?: claveCifradoSoloDesarrollo)
    environment("TESORERIA_CLIENT_SECRET", System.getenv("TESORERIA_CLIENT_SECRET") ?: secretoTesoreriaSoloDesarrollo)
}
