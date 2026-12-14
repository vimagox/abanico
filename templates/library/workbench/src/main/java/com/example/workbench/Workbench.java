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
                // a person accepts each component here, once tried; the file is committed (an agent never writes it)
                .accepted("abanico/accepted.txt")
                .launch(args);
    }
}
