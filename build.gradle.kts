plugins { id("net.fabricmc.fabric-loom") }
version = "${property("mod.version")}+${property("mod.jar_label")}"
base.archivesName = "factory-blueprints"
fabricApi {
    configureTests {
        createSourceSet = true
        modId = "factoryblueprints-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}
dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
}
tasks.processResources {
    val props = mapOf("version" to project.version, "minecraft" to project.property("mod.mc_range"), "java" to 25,
        // Fabric has no world drawing event on 1.21.9, so only that version gets our own.
        "world_draw" to if (sc.current.version == "1.21.9") ",\"WorldDraw\"" else "")
    inputs.properties(props)
    filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(props) }
}
tasks.withType<JavaCompile>().configureEach { options.release = 25; options.encoding = "UTF-8" }
tasks.register<Copy>("collect") { from(tasks.named("jar")); into(rootProject.layout.projectDirectory.dir("jars")) }
