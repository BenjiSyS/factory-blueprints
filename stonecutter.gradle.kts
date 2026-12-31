plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") version "1.20.2" apply false
    id("net.fabricmc.fabric-loom-remap") version "1.20.2" apply false
}
stonecutter active "26.3"

// Names Mojang changed; the source has the new ones.
stonecutter parameters {
    replacements {
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
            replace("dimension().location()", "dimension().identifier()")
            replace("net.minecraft.Util", "net.minecraft.util.Util")
        }
        string(current.parsed >= "1.21.5") {
            replace("quad.getDirection()", "quad.direction()")
            replace("q.getVertices()", "q.vertices()")
        }
        string(current.parsed >= "1.21.9") { replace(".setScreen(", ".setScreenAndShow(") }
    }
}
