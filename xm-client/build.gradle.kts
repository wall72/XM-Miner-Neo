plugins {
    java
    application
}

// 실행과 배포본(SPEC-20261222-client-resources-run REQ-7, REQ-8).
// 기본 앱 홈(~/.xmminer)은 시작 스크립트가 아니라 XMAppHome이 정합니다(D-6).
application {
    mainClass = "xmminer.xmclient.XMMiner"
}

tasks.named<JavaExec>("run") {
    // ./gradlew :xm-client:run -PminerDir=<폴더> 로 앱 홈을 바꿉니다.
    // 상대 경로는 저장소 루트 기준으로 풉니다(SPEC-20261223-client-ui-english-dialogs REQ-11, D-7).
    (findProperty("minerDir") as String?)?.let { systemProperty("minerdir", rootProject.file(it).absolutePath) }
}

distributions {
    main {
        contents {
            from(rootProject.file("LICENSE"))
            from(rootProject.file("NOTICE"))
            // 설명서가 ../README.md를 가리키므로 저장소와 같은 배치로 함께 넣습니다.
            from(rootProject.file("README.md"))
            from(rootProject.file("docs/manual.ko.md")) {
                into("docs")
            }
            from(rootProject.file("licenses")) {
                into("licenses")
            }
        }
    }
}

dependencies {
    // 서버는 같은 프로세스에서 뜨지만 클라이언트 코드는 컴파일 의존 없이 HTTP와 xm-api의 LocalServer로만 씁니다
    // (SPEC-20261225-rest-cutover REQ-1, REQ-3). 테스트는 서버 클래스를 직접 부릅니다.
    runtimeOnly(project(":xm-server"))
    testImplementation(project(":xm-server"))
    implementation(project(":xm-core"))
    implementation(libs.jfreechart)
    // REST 클라이언트(SPEC-20261223-rest-foundation REQ-11): 계약 모듈과 Jackson 3, 버전은 Boot BOM이 정합니다.
    implementation(project(":xm-api"))
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.jackson.databind)
    // 로그 구현(Logback)과 logback.xml은 실행할 때 xm-server가 가져옵니다.
    implementation(libs.slf4j.api)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    systemProperty("java.awt.headless", "true")
    // 비밀 값이 로그에 없는지 보는 테스트가 DEBUG 줄까지 검사하게 합니다.
    systemProperty("xm.log.level", "DEBUG")
    // BundledResourceTest가 소스의 이미지 이름을 훑습니다(SPEC-20261222-client-resources-run AC-2).
    systemProperty("xm.client.src.dir", file("src/main/java").absolutePath)
    // REST 프록시 동등성 테스트가 C3 특성화 테스트와 같은 샘플과 lib 메타를 씁니다(SPEC-20261223-rest-table-vnode AC-5).
    val samplesDir = rootProject.file("xmfiles")
    val libmetaDir = rootProject.file("xm-core/src/main/resources/xmminer/xmlib/xmlibmeta")
    inputs.dir(samplesDir).withPropertyName("xmSamples")
    inputs.dir(libmetaDir).withPropertyName("xmLibmeta")
    systemProperty("xm.samples.dir", samplesDir.absolutePath)
    systemProperty("xm.libmeta.dir", libmetaDir.absolutePath)
    // 테스트가 사용자 홈의 DB 비밀번호 키(~/.xmminer-secret)를 만들거나 읽지 않게 build 폴더 아래로 둡니다
    // (SPEC-20261225-db-password-crypto Plan 2).
    systemProperty("xmminer.keyfile",
        layout.buildDirectory.file("xmminer-test-secret/secret.key").get().asFile.absolutePath)
}
