plugins { java }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation("com.android.tools.build:apksig:8.11.1")
}

tasks.jar {
    archiveFileName.set("Sign Cookies.jar")
    manifest.attributes["Main-Class"] = "CookiesSigner"
    doFirst {
        manifest.attributes["Class-Path"] = configurations.runtimeClasspath.get().files.joinToString(" ") { "lib/" + it.name }
    }
}

tasks.register<Sync>("kit") {
    dependsOn(tasks.jar)
    into(layout.buildDirectory.dir("kit"))
    from(tasks.jar)
    from(configurations.runtimeClasspath) { into("lib") }
    from("Cookies.crt", "certificate.sha256", "START-HERE.txt")
    from(rootProject.file("licenses/APACHE-2.0.txt")) { rename { "apksig-APACHE-2.0.txt" } }
}
