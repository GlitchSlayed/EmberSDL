plugins { id("net.neoforged.moddev.legacyforge") }
val node = project.name
require(node.substringAfter('-') == sc.current.version.toString()) {
    "Unexpected Stonecutter Minecraft version for $node: ${sc.current.version}"
}
layout.buildDirectory.set(rootProject.layout.projectDirectory.dir("$node/build"))
apply(from = rootProject.file("$node/build.gradle"))
