plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}
android {
    namespace = "com.alquran.data"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17); freeCompilerArgs.add("-Xannotation-default-target=param-property") } }
room { schemaDirectory("$projectDir/schemas") }
dependencies {
    api(project(":core:domain"))
    api(libs.coroutines.android)
    api(libs.room.runtime)
    api(libs.work)
    api(libs.retrofit)
    api(libs.okhttp)
    ksp(libs.room.compiler)
    implementation(libs.core.ktx)
    implementation(libs.datastore)
    implementation(libs.retrofit.serialization)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.work)
    ksp(libs.hilt.androidx.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockserver)
    testImplementation(libs.work.testing)
}
