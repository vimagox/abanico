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

## Once: the template's repository

People start a library from `vimagox/abanico-template`, which only `.github/workflows/template.yml` writes.

1. Create it, public, with a first commit on `main` (the workflow checks that branch out), and mark it a template:

   ```sh
   gh repo create vimagox/abanico-template --public --add-readme --disable-issues \
     --description "Start a JavaFX component library with Abanico. A copy: changes go to vimagox/abanico, templates/library."
   gh repo edit vimagox/abanico-template --template
   ```

2. Make a key pair for it alone. The public half is a deploy key of `abanico-template`, with write access; the private half is the
   secret `ABANICO_TEMPLATE_DEPLOY_KEY` of `vimagox/abanico`. Then delete both files.
3. Run the workflow by hand from `main`: `gh workflow run template.yml`.

Dependabot opens pull requests there, as it does in the projects made from it. Make the change in `templates/library` and close them.

## Each release

1. Make sure `main` is green on every Java version in CI. On the `release-x.y.z` branch, set the template's Abanico
   version to x.y.z, in `templates/library/gradle/libs.versions.toml`: the tag's workflow refuses to publish a template that names another.
2. **Rehearse it, as a user would.** The user docs speak of the released version from Maven Central only; the candidate goes to Maven
   local under that same version, unsigned, and a project of yours follows the docs word for word:

   ```sh
   ./gradlew publishLocal -Pversion=0.1.0
   ```

   In that project (made by following the docs), give every Gradle command the init script, which adds
   Maven local for Abanico's group only. The project names Central alone, as the docs do, so a wrong snippet fails here:

   ```sh
   ./gradlew build --init-script <abanico>/gradle/try-local.init.gradle.kts
   ```

   Or start from the template: `TO=~/try-x.y.z templates/try.sh` makes a project from `templates/library` (at the version
   set in step 1), publishes the candidate under that version and builds it.

   Go through the workflow there: the workbench, `abanicoCheck`, `abanicoMcp` with an agent, a look test. The docs for the version wait
   on the `release-x.y.z` branch (main publishes the site, which must not point at a version Central does not have yet); fix what the
   rehearsal finds, in Abanico or in those docs, and publish locally again. When it is done, take the local copy away, so that
   from now on the version comes from Central (publishLocal prints the command): `rm -rf ~/.m2/repository/co/vimagox/abanico/*/0.1.0`.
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

   A deployment can also be a rehearsal of Central's side: upload, look at it once it is Validated, and press **Drop** instead.
   Nothing of a dropped deployment stays.
5. Once search for `co.vimagox.abanico` on <https://central.sonatype.com> shows it, merge `release-x.y.z` into `main`: the site and the
   README now speak of the new version.
6. Tag it: `git tag v0.1.0 && git push origin v0.1.0`, and set `version` in `gradle.properties` to the next `-SNAPSHOT`. The tag also
   copies `templates/library` to `vimagox/abanico-template` (`.github/workflows/template.yml`), once it builds with Abanico from
   Central. A failure there publishes nothing: run the workflow again, or fix the template on `main` and run it by hand from there.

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
