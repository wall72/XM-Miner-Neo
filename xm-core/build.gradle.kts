plugins {
    `java-library`
}

dependencies {
    // 파일 X노드 타입과 xm-api record 사이의 변환기(FileNodeDtos)가 공개 시그니처에 record를 씁니다
    // (SPEC-20261225-rest-cutover REQ-2).
    api(project(":xm-api"))
    // 로그는 SLF4J로 남깁니다. 버전은 Boot BOM이 정하고, 구현(Logback)과 logback.xml은 xm-server가 가져옵니다.
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.slf4j.api)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
