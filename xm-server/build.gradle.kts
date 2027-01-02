plugins {
    java
}

dependencies {
    implementation(project(":xm-core"))
    // DB X노드의 Oracle 19c Thin 드라이버(SPEC-20261223-oracle19c-only REQ-1, 상위 D-6). 클라이언트에는 이 모듈 의존으로 따라갑니다.
    runtimeOnly(libs.ojdbc17)

    // 내장 REST 서버(SPEC-20261223-rest-foundation REQ-2, D-1, D-2). Boot Gradle 플러그인 없이 BOM만 씁니다.
    implementation(project(":xm-api"))
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.slf4j.api)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Boot 플러그인이 하던 -parameters를 직접 넣습니다. 빠지면 경로 변수 이름 해석이 런타임에 실패합니다(SPEC-20261223-rest-foundation D-2).
tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

tasks.test {
    // 특성화 테스트 JVM 설정(SPEC-20261222-server-characterization REQ-2, REQ-3).
    // 노드가 정적 상태와 전역 minerdir 속성을 쓰므로 병렬 실행은 켜지 않습니다.
    val samplesDir = rootProject.file("xmfiles")
    val libmetaDir = rootProject.file("xm-core/src/main/resources/xmminer/xmlib/xmlibmeta")
    val goldenDir = (findProperty("goldenDir") as String?)?.let { file(it) }
        ?: file("src/test/resources/golden")
    val updateGolden = (findProperty("updateGolden") as String?) ?: "false"
    val invariantSelftest = (findProperty("invariantSelftest") as String?) ?: "false"

    inputs.dir(samplesDir).withPropertyName("xmSamples")
    inputs.dir(libmetaDir).withPropertyName("xmLibmeta")
    inputs.files(fileTree(goldenDir)).withPropertyName("xmGolden")
    inputs.property("xmGoldenDir", goldenDir.absolutePath)
    inputs.property("xmGoldenUpdate", updateGolden)
    inputs.property("xmInvariantSelftest", invariantSelftest)

    systemProperty("user.timezone", "Asia/Seoul")
    systemProperty("user.language", "ko")
    systemProperty("user.country", "KR")
    systemProperty("java.awt.headless", "true")
    // 비밀 값이 로그에 없는지 보는 테스트가 DEBUG 줄까지 검사하게 합니다.
    systemProperty("xm.log.level", "DEBUG")
    systemProperty("xm.samples.dir", samplesDir.absolutePath)
    systemProperty("xm.libmeta.dir", libmetaDir.absolutePath)
    systemProperty("xm.golden.dir", goldenDir.absolutePath)
    systemProperty("xm.golden.update", updateGolden)
    systemProperty("xm.invariant.selftest", invariantSelftest)
    // 테스트가 사용자 홈의 DB 비밀번호 키(~/.xmminer-secret)를 만들거나 읽지 않게 build 폴더 아래로 둡니다
    // (SPEC-20261225-db-password-crypto Plan 2).
    systemProperty("xmminer.keyfile",
        layout.buildDirectory.file("xmminer-test-secret/secret.key").get().asFile.absolutePath)

    maxParallelForks = 1
}
