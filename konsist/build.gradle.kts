plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.junit)
}

// Konsist reads the other modules' sources from the repository root.
tasks.test {
    workingDir = rootDir
    inputs.files(fileTree("$rootDir/designsystem/src/main"), fileTree("$rootDir/app/src/main"))
}
