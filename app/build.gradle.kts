import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import top.sacz.buildplugin.BuildVersionConfig

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlinx.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
}

extensions.configure<ApplicationExtension> {
    namespace = BuildVersionConfig.applicationId
    compileSdk {
        version = release(BuildVersionConfig.compileSdk) {
            minorApiLevel = BuildVersionConfig.compileSdkMinor
        }
    }

    defaultConfig {
        applicationId = BuildVersionConfig.applicationId
        minSdk = BuildVersionConfig.minSdk
        targetSdk = BuildVersionConfig.targetSdk
        versionCode = 46
        versionName = "3.4-custom-v3.12"

        buildConfigField("long", "BUILD_TIME", System.currentTimeMillis().toString())

        signingConfigs {
            create("release") {
                val keystorePath = System.getenv("KEYSTORE_PATH")
                if (keystorePath != null) {
                    storeFile = file(keystorePath)
                    storePassword = System.getenv("KEYSTORE_PASSWORD")
                    keyAlias = System.getenv("KEY_ALIAS")
                    keyPassword = System.getenv("KEY_PASSWORD")
                }
            }
        }

        ndk {
            abiFilters.add("arm64-v8a") // 只编译arm64 v8a的lib, 因为qq只支持arm64 v8a
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (System.getenv("KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    androidResources {
        additionalParameters.addAll(listOf("--allow-reserved-package-id", "--package-id", "0x42"))
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = BuildVersionConfig.javaVersion
        targetCompatibility = BuildVersionConfig.javaVersion
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                output.versionName.map { "Tim小助手_$it-${variant.buildType}.apk" }
            )
        }
    }
}

dependencies {
    // 安卓依赖
    implementation(libs.material)
    implementation(libs.androidx.appcompat)

    // Compose
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.runtime.core)
    implementation(libs.androidx.lifecycle.viewmodel.core)
    implementation(libs.androidx.savedstate)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    // COUI
    implementation(libs.coui)
    // MiuiX
    implementation(libs.miuix.android)
    implementation(libs.miuix.preference.android)

    // FastJson
    implementation(libs.fastjson2)
    implementation(libs.fastjson2.kotlin)
    // 图片加载库
    implementation(libs.glide)
    // 键值存储库
    implementation(libs.fastkv)
    // 动态字节库
    implementation(libs.byte.buddy.android)
    // 网络库
    implementation(libs.okhttp3)
    implementation(libs.retrofit2)
    implementation(libs.retrofit2.kotlinx.serialization)
    // 标准库
    implementation(libs.kotlin.stdlib)
    // 反射库
    implementation(libs.kotlin.reflect)
    // 适配器库
    implementation(libs.base.recyclerview.helper)

    // 防撤回 ProtoBuf 解析库
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.protobuf)
    // 动态解析 ProtoBuf
    implementation(libs.protobuf.java)

    // XpHelper
    implementation(libs.xphelper)

    // DialogX
    implementation(libs.suzhelan.dialogx)
    implementation(libs.suzhelan.dialogx.materialstyle)

    // 注解处理器
    ksp(project(":annotation-scanner"))

    // Xposed 兼容层（legacy / libxposed API 101）
    implementation(project(":libs:xposed-compatible"))
}
