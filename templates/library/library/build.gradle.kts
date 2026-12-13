// The library: the components, what applications depend on. Java 8 bytecode, no dependency but JavaFX (which the app brings),
// tests included: Abanico is the workbench's alone.
plugins {
    id("java8-javafx")
}

description = "Example components: rename them, and this, to your own."
