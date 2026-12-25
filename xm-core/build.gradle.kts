plugins {
    `java-library`
}

dependencies {
    // 파일 X노드 타입과 xm-api record 사이의 변환기(FileNodeDtos)가 공개 시그니처에 record를 씁니다
    // (SPEC-20261225-rest-cutover REQ-2).
    api(project(":xm-api"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
