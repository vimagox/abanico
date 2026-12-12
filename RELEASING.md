# Releasing to Maven Central

The build is ready: `./gradlew publishToCentral -Pversion=x.y.z` stages every published artifact, checks the bundle and uploads it to
the Central Portal, where a person looks at it and presses Publish. What it publishes, all in the group `co.vimagox.abanico`:

| Artifact | What it is |
|---|---|
| `abanico-api`, `abanico-app`, `abanico-test`, `abanico-cli` | the libraries and the command line, with sources and javadoc jars |
| `abanico-gradle-plugin` | the Gradle plugin, with sources and javadoc jars |
| `co.vimagox.abanico.gradle.plugin` | the plugin's marker, so `plugins { id("co.vimagox.abanico") version "x.y.z" }` finds it |

Each with a POM Central accepts (name, description, URL, MIT licence, developer, source control), Gradle module metadata, checksums and
a signature. JavaFX is not in any POM: an application brings its own. The bytecode is Java 8 whichever JDK builds it.

## Once: what a person does

These need an account, a key or the domain, so an agent does not do them.

1. **An account on the Central Portal.** Sign in at <https://central.sonatype.com> (a GitHub sign-in works).
2. **The namespace `co.vimagox`.** In the portal, *Namespaces* → *Add namespace* → `co.vimagox`. The portal shows a verification key
   (a short random text).
3. **Prove the domain.** Add a DNS record on `vimagox.co` (its DNS is at Cloudflare): *DNS* → *Records* → *Add record*: type `TXT`,
   name `@` (the domain itself), content the verification key, TTL Auto. Wait a few minutes (`dig +short TXT vimagox.co` shows it), then
   press *Verify namespace* in the portal. The record can be removed once the namespace is verified.
4. **A user token.** In the portal, your account → *Generate User Token*. It is a user name and a password for publishing (not your sign-in).
   Keep them in `~/.gradle/gradle.properties`, outside the repository:

   ```properties
   centralUsername=<token user name>
   centralPassword=<token password>
   ```

5. **A signing key.** Central wants every file signed with an OpenPGP key whose public half is on a key server:

   ```sh
   gpg --quick-gen-key "<name> <email>" ed25519 sign 3y               # the name and e-mail the signatures show
   gpg --list-secret-keys --keyid-format short              # the key's id: the 8 characters after ed25519/
   gpg --keyserver keys.openpgp.org --send-keys <key id>    # keys.openpgp.org mails a link to confirm the address, when it has one
   gpg --keyserver keyserver.ubuntu.com --send-keys <key id>
   ```

   Then give it to Gradle, again in `~/.gradle/gradle.properties`, either as your gpg's key:

   ```properties
   signing.gnupg.executable=gpg
   signing.gnupg.keyName=<key id>
   signing.gnupg.passphrase=<its passphrase>
   ```

   or exported (for CI, as `ORG_GRADLE_PROJECT_signingInMemoryKey` and `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`):

   ```properties
   signingInMemoryKey=<the output of gpg --armor --export-secret-keys <key id>, its new lines as \n>
   signingInMemoryKeyPassword=<its passphrase>
   ```

   Keep a copy of the key (and a revocation certificate: `gpg --gen-revoke <key id>`) somewhere safe. Never commit it.

## Each release

1. Make sure `main` is green on every Java version in CI.
2. Try it first from Maven local (`~/.m2`), unsigned, in a project of your own:

   ```sh
   ./gradlew publishToMavenLocal :gradle-plugin:publishToMavenLocal -Pcentral.sign=false
   ```

   That is `0.1.0-SNAPSHOT` (the version in `gradle.properties`), so it never stands in for the release. The project asks for
   `mavenLocal()` first, in `pluginManagement { repositories { ... } }` and in its `repositories { ... }`, and for that version: the
   plugin as `id("co.vimagox.abanico") version "0.1.0-SNAPSHOT"`, the libraries as `co.vimagox.abanico:abanico-app:0.1.0-SNAPSHOT`.
3. Look at what would go, without uploading:

   ```sh
   ./gradlew stageForCentral -Pversion=0.1.0
   ```

   It writes `build/central/abanico-0.1.0.zip` and says "The bundle is complete: signed, with checksums, sources and javadoc", or what is
   missing.
4. Upload it:

   ```sh
   ./gradlew publishToCentral -Pversion=0.1.0
   ```

   It refuses a `-SNAPSHOT` version, an unsigned bundle or missing credentials. The deployment waits in the portal
   (<https://central.sonatype.com/publishing/deployments>): look at its files, then press **Publish**. (`-Pcentral.publish=automatic`
   publishes as soon as Central has validated it.) It reaches Maven Central in about half an hour; search.maven.org shows it later.
5. Tag it: `git tag v0.1.0 && git push origin v0.1.0`, and set `version` in `gradle.properties` to the next `-SNAPSHOT`.

A version on Central can never be changed or taken back: a mistake is fixed by the next version.

## Using the Gradle plugin from Central

The plugin is on Maven Central, not on the Gradle Plugin Portal, so a project asks for it there:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
```
