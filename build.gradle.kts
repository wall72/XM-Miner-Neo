// 모든 Java 모듈 공통 설정: Java 21 툴체인, UTF-8 소스, JUnit Platform.
subprojects {
    version = "2.0.0-alpha.1"

    plugins.withType<JavaPlugin> {
        extensions.configure<JavaPluginExtension> {
            toolchain {
                languageVersion = JavaLanguageVersion.of(21)
            }
        }
        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
        }
        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
        }
    }
}
