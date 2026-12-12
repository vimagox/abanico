// Abanico from Maven local (./gradlew publishLocal), for a project that is set up as the docs say: Central only. Give it to that
// project's Gradle, which then also looks in Maven local, for Abanico's group alone:
//
//     ./gradlew build --init-script <abanico>/gradle/try-local.init.gradle.kts
//
// The project itself never names Maven local, so a docs snippet that is wrong fails here too.
fun RepositoryHandler.abanicoLocal() = mavenLocal { content { includeGroup("co.vimagox.abanico") } }

settingsEvaluated {
    // the plugin and its marker; with no repositories of its own, Gradle's default (the Plugin Portal) stays
    val plugins = pluginManagement.repositories
    if (plugins.isEmpty()) plugins.gradlePluginPortal()
    plugins.abanicoLocal()

    // the libraries: where the settings list repositories, there (a project may not add its own); else in every project
    val shared = dependencyResolutionManagement.repositories
    if (shared.isNotEmpty()) shared.abanicoLocal()
    else gradle.allprojects { repositories.abanicoLocal() }
}
