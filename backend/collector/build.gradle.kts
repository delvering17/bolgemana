plugins {
    java
    id("org.springframework.boot")
    id("io.spring.dependency-management")
}

extra["springAiVersion"] = "2.1.0"

dependencies {
    implementation(project(":core"))

    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.ai:spring-ai-starter-model-openai")
    implementation("org.jsoup:jsoup:1.24.1")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:${property("springAiVersion")}")
    }
}

