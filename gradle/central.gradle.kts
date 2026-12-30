// Publishing to Maven Central, for each published module (abanico-api, -app, -test, -cli and the Gradle plugin's build):
// sources and javadoc jars, the POM Central asks for, a signature when a key is given, and a local staging repository
// (build/central at the repository's root) that the root build's publishToCentral bundles and uploads.
//
// The signing key is read from Gradle properties or the environment, never from the repository:
//   signingInMemoryKey, signingInMemoryKeyPassword (ORG_GRADLE_PROJECT_signingInMemoryKey...): an ASCII-armoured secret key;
//   or signing.gnupg.keyName (and gpg on the PATH): the local gpg's key.
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository
import org.gradle.plugins.signing.SigningExtension

apply(plugin = "maven-publish")
apply(plugin = "signing")

configure<JavaPluginExtension> {
    withSourcesJar()
    withJavadocJar()
}

// the version in the jar, read at run time (the MCP server's serverInfo, the command line's --version)
tasks.named<Jar>("jar") {
    manifest { attributes("Implementation-Title" to project.name, "Implementation-Version" to project.version.toString()) }
}

// the Gradle plugin is a build of its own, in gradle-plugin/: its staging repository is the main build's
val repositoryRoot: File = if (rootProject.name == "abanico-gradle-plugin") rootDir.parentFile else rootDir

configure<PublishingExtension> {
    repositories {
        maven {
            name = "staging"
            url = uri(repositoryRoot.resolve("build/central/repository"))
        }
    }
    // java-gradle-plugin makes its own publications (the plugin and its marker); a library gets one here
    if (!pluginManager.hasPlugin("java-gradle-plugin")) {
        publications.create("maven", MavenPublication::class.java) {
            from(components.getByName("java"))
        }
    }
    publications.withType(MavenPublication::class.java).configureEach {
        pom {
            name.set(project.name)
            description.set(provider { project.description ?: "Abanico: develop, show, document and check JavaFX components in all their variants." })
            url.set("https://vimagox.dev/abanico/")
            inceptionYear.set("2026")
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/licenses/MIT")
                    distribution.set("repo")
                }
            }
            developers {
                developer {
                    id.set("vimagox")
                    name.set("vimagox")
                    url.set("https://github.com/vimagox")
                }
            }
            scm {
                url.set("https://github.com/vimagox/abanico")
                connection.set("scm:git:https://github.com/vimagox/abanico.git")
                developerConnection.set("scm:git:ssh://git@github.com/vimagox/abanico.git")
            }
            issueManagement {
                system.set("GitHub")
                url.set("https://github.com/vimagox/abanico/issues")
            }
        }
    }
}

// each publication's earlier files of this version go first: a jar built again next to an old signature would pass the bundle's
// check (a .asc beside every file) and fail at Central, whose signature no longer matches
tasks.withType(PublishToMavenRepository::class.java).configureEach {
    doFirst {
        val p = publication
        if (repository.name == "staging")
            project.delete(repositoryRoot.resolve("build/central/repository/${p.groupId.replace('.', '/')}/${p.artifactId}/${p.version}"))
    }
}

// publishLocal (the root build's) never signs: what it publishes stays on this machine
val localOnly = (gradle.parent?.startParameter ?: gradle.startParameter).taskNames.any { it == "publishLocal" || it == ":publishLocal" }

configure<SigningExtension> {
    val key = findProperty("signingInMemoryKey") as String?
    val publications = the<PublishingExtension>().publications
    when {
        // -Pcentral.sign=false: nothing signed, for trying a version from Maven local before a release; the key is left alone
        localOnly || findProperty("central.sign") == "false" -> {}
        key != null -> {
            useInMemoryPgpKeys(findProperty("signingInMemoryKeyId") as String?, key, findProperty("signingInMemoryKeyPassword") as String?)
            sign(publications)
        }
        findProperty("signing.gnupg.keyName") != null -> {
            useGpgCmd()
            sign(publications)
        }
        // no key: the artifacts are staged unsigned, to look at; publishToCentral refuses them
    }
}
