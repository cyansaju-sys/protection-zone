plugins {
    java
}

group = "dev.protectonzone"
version = "0.1.1"

val paperVersion: String by project
val javaVersion: String by project

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperVersion")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion.toInt()))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

// ./gradlew prod → compila y deja solo el jar final en prod/ (listo para subir al servidor).
// prod/ se vacía en cada ejecución, así no quedan jars de versiones anteriores.
tasks.register<Sync>("prod") {
    group = "build"
    description = "Compila el plugin y copia el jar a prod/."
    from(tasks.jar)
    into(layout.projectDirectory.dir("prod"))
}
