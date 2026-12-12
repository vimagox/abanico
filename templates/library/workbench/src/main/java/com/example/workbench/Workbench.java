package com.example.workbench;

import co.vimagox.abanico.app.Abanico;

/** The library's components in all their variants: {@code ./gradlew :workbench:run}. */
public final class Workbench {

    private Workbench() {
    }

    public static void main(String[] args) {
        Abanico.create()
                .title("Example components")
                .sourceRoot("src/main/java")
                .launch(args);
    }
}
