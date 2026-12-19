plugins {
    base
    id("dev.kikugie.stonecutter")
}
stonecutter active "fabric-26.1.2" /* [SC] DO NOT EDIT */

// The controller owns the complete graph. No generated version directory is a source of truth.
apply(from = rootProject.file("gradle/controller.gradle"))
