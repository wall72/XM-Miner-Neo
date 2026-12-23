plugins {
    java
}

dependencies {
    implementation(project(":xm-core"))
    // DB X노드의 Oracle 19c Thin 드라이버(SPEC-20261223-oracle19c-only REQ-1, 상위 D-6). 클라이언트에는 이 모듈 의존으로 따라갑니다.
    runtimeOnly(libs.ojdbc17)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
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
    systemProperty("xm.samples.dir", samplesDir.absolutePath)
    systemProperty("xm.libmeta.dir", libmetaDir.absolutePath)
    systemProperty("xm.golden.dir", goldenDir.absolutePath)
    systemProperty("xm.golden.update", updateGolden)
    systemProperty("xm.invariant.selftest", invariantSelftest)

    maxParallelForks = 1
}
