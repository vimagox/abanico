# Sharing a library's variants

A component library can publish its variants, and a workbench that depends on the library shows them beside its own components: to
look at a component before using it, to try its inputs, and to build on it. They are shown, never checked or moved from there.

## In the workbench

Nothing to set up: the library's variants are `VariantSet`s registered in its jar's `META-INF/services/co.vimagox.abanico.VariantSet`,
and the `ServiceLoader` finds them as it finds the workbench's own. Each set names its library:

```java
public final class AcmeFieldVariants implements VariantSet {
    public void describe(Catalog catalog) {
        catalog.component("Fields", "AcmeField").variant("Plain", () -> new AcmeField());
    }

    @Override
    public String library() {
        return "Acme components";            // its components show under this name, after the workbench's own
    }
}
```

The same sets are the library's own in its own workbench, and checked there: a set that names its library is another library's only when
its class comes from a jar (a dependency). From the project's own classes (its tests, its `run`, `abanicoCheck`), it is the workbench's
own. To add one by hand as another library's, `catalog.addLibrary(set)`.

In the window:

- The library's components are in a group of its name at the end of the tree, marked "library", and in a card of their own on the home
  page. Their ids start with the name (`Acme components/Fields/AcmeField/Plain`).
- Their **Checks** tab shows the accessibility rules they break as shown, but no pictures and no Approve: pictures are the library's.
- Their **Source** tab reads the library's sources jar: on the classpath, beside the jar (`acme-variants-1.0-sources.jar` next to
  `acme-variants-1.0.jar`), or in Gradle's cache. When there is none it says so, and how to add it.
- `Abanico.create().showLibraries(false)` hides them all.

The checks (`abanicoCheck`, `@RunWith(AbanicoRunner.class)`, `check_variants`), `abanicoExport` and `abanicoPromote` leave them alone:
they check and move the workbench's own components only. `list` and `manifest` show them, marked with their library.

## Publishing them

Publish the variants apart from the library, as `<name>-variants`, so an application that uses the library does not carry them:

```
acme-components             the components; no dependency on Abanico
acme-components-variants    the VariantSets (with library() named) and their META-INF/services file; depends on acme-components
                            and on abanico-api
```

In a library repository (see [Workflows](workflows.md)) that is the workbench module, published:

```kotlin
// workbench/build.gradle.kts
plugins { `java-library`; `maven-publish`; id("co.vimagox.abanico") }

dependencies {
    api(project(":library"))
    api("co.vimagox.abanico:abanico-api:0.1.0")      // VariantSet, Catalog: what the variants are written with
    implementation("co.vimagox.abanico:abanico-app:0.1.0")   // the workbench's own main; leave it out of a variants-only module
}

java { withSourcesJar() }                              // the Source tab reads it

publishing {
    publications.create<MavenPublication>("variants") {
        artifactId = "acme-components-variants"
        from(components["java"])
    }
}
```

Keep the workbench's `main` (the class that opens Abanico) and its checks out of the published jar if you can: a module of its own for
the variants, and the workbench depending on it, is the cleanest. To make the Source tab work without a sources jar, a library may also
put its variants' `.java` files in the variants jar (`tasks.jar { from(sourceSets.main.get().allJava) }`).

## Using them

```kotlin
// a workbench that builds on the library
dependencies {
    implementation("com.acme:acme-components-variants:1.0")
    runtimeOnly("com.acme:acme-components-variants:1.0:sources")   // only if Gradle does not find the sources jar on its own
}
```

The library's variants then show in the workbench's window, after its own components.
