import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 서명 정보는 저장소에 올리지 않는다. 파일이 없으면 디버그 키로 서명한다.
val keystore = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.reader()?.use { load(it) }
}

android {
    namespace = "io.github.chohyungun.desktoppets"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.chohyungun.desktoppets"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.3.0"
    }
    signingConfigs {
        if (keystore.isNotEmpty()) create("release") {
            storeFile = rootProject.file(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    // 기본판은 권한을 더 요구하지 않는다. 버튼판에는 앱 버튼 위에 앉기 위한 접근성 서비스가 들어간다.
    flavorDimensions += "spots"
    productFlavors {
        create("basic") { dimension = "spots" }
        create("buttons") { dimension = "spots" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { checkReleaseBuilds = false }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("pages"))
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

// 그림과 움직임은 컴퓨터 버전과 같은 index.html을 쓴다. 글꼴만 앱에 넣은 파일로 바꾼다.
val copyPages by tasks.registering(Copy::class) {
    for (pet in listOf("corgi", "cat")) from(rootProject.file("../$pet/index.html")) { rename { "$pet.html" } }
    into(layout.buildDirectory.dir("pages"))
    filteringCharset = "UTF-8"
    filter { line: String ->
        if ("fonts.googleapis.com" in line) "<style>@font-face{font-family:Jua;src:url(Jua-Regular.ttf)}</style>" else line
    }
}
tasks.named("preBuild") { dependsOn(copyPages) }
