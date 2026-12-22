plugins {
    java
}

dependencies {
    // 클라이언트는 서버 클래스를 같은 프로세스에서 직접 부릅니다(SPEC-20261222-client-build-jfreechart D-1).
    implementation(project(":xm-server"))
    implementation(project(":xm-core"))
    implementation(libs.jfreechart)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    systemProperty("java.awt.headless", "true")
    // BundledResourceTest가 소스의 이미지 이름을 훑습니다(SPEC-20261222-client-resources-run AC-2).
    systemProperty("xm.client.src.dir", file("src/main/java").absolutePath)
}
