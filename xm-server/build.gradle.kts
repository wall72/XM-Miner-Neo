plugins {
    java
}

dependencies {
    implementation(project(":xm-core"))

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
