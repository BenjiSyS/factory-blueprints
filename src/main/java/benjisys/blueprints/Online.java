package benjisys.blueprints;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The only things that use the internet: asking GitHub for the newest release, sending a report the player wrote, and asking whether it is done. */
final class Online {
    /** Fixed here on purpose: nothing GitHub answers can change where the link in the chat goes. */
    private static final URI PAGE = URI.create("https://github.com/BenjiSyS/factory-blueprints/releases/latest");
    static final int MAX_TEXT = 1000;
    private static final long HOUR = 3_600_000;
    // Not final: the test points them at itself.
    static URI releases = URI.create("https://api.github.com/repos/BenjiSyS/factory-blueprints/releases/latest");
    static URI reports = URI.create("https://blueprints.benjiserver.com/report");
    /** The reports page answers for 50 at a time. */
    private static final int MAX_ASKED = 50;

    private static BlueprintMod mod;
    private static HttpClient client;
    private static String newest;
    private static long asked;

    private Online() {}

    static void register(BlueprintMod it) {
        mod = it;
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
            check(mc);
            askDone(mc);
        });
    }

    /** Tells the player which of their own reports are finished. Each one once. */
    static void askDone(Minecraft mc) {
        if (mod.saved.reports.isEmpty()) return;
        String ids = mod.saved.reports.stream().map(String::valueOf).collect(Collectors.joining(","));
        send(HttpRequest.newBuilder(reports.resolve("/done?ids=" + ids))).whenComplete((answer, error) -> mc.execute(() -> {
            if (mc.player == null) return;
            try {
                if (error != null || answer.statusCode() != 200) throw new IllegalStateException(error != null ? error.toString() : "status " + answer.statusCode());
                for (JsonElement e : JsonParser.parseString(answer.body()).getAsJsonArray()) {
                    JsonObject o = e.getAsJsonObject();
                    String text = o.get("text").getAsString().replaceAll("[\\p{Cntrl}\u00a7]+", " ");
                    boolean done = o.get("status").getAsString().equals("done");
                    if (mod.saved.reports.remove(o.get("id").getAsLong())) say(mc, line("Your report. " + (done ? "Done: " : "Will not be done: ") + text));
                }
                mod.saved.save(mod.saveFile);
            } catch (RuntimeException e) {
                BlueprintMod.LOG.info("Could not ask about the reports: {}", e.toString());
            }
        }));
    }

    /** Tells in the chat when there is a newer release. Asks GitHub once an hour at most. */
    static void check(Minecraft mc) {
        if (System.currentTimeMillis() - asked < HOUR) { tell(mc); return; }
        asked = System.currentTimeMillis();
        send(HttpRequest.newBuilder(releases).header("Accept", "application/vnd.github+json")).whenComplete((answer, error) -> mc.execute(() -> {
            try {
                if (error != null || answer.statusCode() != 200) throw new IllegalStateException(error != null ? error.toString() : "status " + answer.statusCode());
                newest = SemanticVersion.parse(JsonParser.parseString(answer.body()).getAsJsonObject().get("tag_name").getAsString().replaceFirst("^v", "")).getFriendlyString();
            } catch (RuntimeException | VersionParsingException e) {
                BlueprintMod.LOG.info("Could not look for an update: {}", e.toString());
            }
            tell(mc);
        }));
    }

    private static void tell(Minecraft mc) {
        if (newest == null || mc.player == null || !newer(newest, version())) return;
        String mine = version();
        say(mc, line("Version " + newest + " is out, you have " + mine.replaceFirst("\\+.*", "") + ". ")
                .append(Component.literal("[Click here to get it]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withUnderlined(true).withClickEvent(link())))
                .append(Component.literal(" Take the file that ends with " + mine.replaceFirst(".*\\+", "+") + ".jar").withStyle(ChatFormatting.GRAY)));
    }

    private static MutableComponent line(String text) {
        return Component.literal("[Factory Blueprints] ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.WHITE));
    }

    private static void say(Minecraft mc, Component text) {
        //? if >=26.1 {
        mc.player.sendSystemMessage(text);
        //?} else {
        /*mc.player.displayClientMessage(text, false);
        *///?}
    }

    private static ClickEvent link() {
        //? if >=1.21.5 {
        return new ClickEvent.OpenUrl(PAGE);
        //?} else {
        /*return new ClickEvent(ClickEvent.Action.OPEN_URL, PAGE.toString());
        *///?}
    }

    /** For the test. */
    static void askAgain() { asked = 0; }

    static boolean newer(String there, String mine) {
        try {
            return SemanticVersion.parse(there).compareTo((net.fabricmc.loader.api.Version) SemanticVersion.parse(mine)) > 0;
        } catch (VersionParsingException e) {
            return false;
        }
    }

    /** For example 1.5.0+26.3 */
    static String version() { return FabricLoader.getInstance().getModContainer("factoryblueprints").orElseThrow().getMetadata().getVersion().getFriendlyString(); }

    /** Gives null when it arrived, otherwise what to tell the player. */
    static CompletableFuture<String> report(boolean idea, String user, String text) {
        JsonObject o = new JsonObject();
        o.addProperty("kind", idea ? "feature" : "bug");
        o.addProperty("user", user);
        o.addProperty("version", version());
        o.addProperty("text", text);
        o.addProperty("source", "mod");
        return send(HttpRequest.newBuilder(reports).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(o.toString()))).handleAsync((answer, error) -> {
            if (error == null && answer.statusCode() / 100 == 2) {
                remember(answer.body());
                return null;
            }
            BlueprintMod.LOG.warn("Report not sent: {}", error != null ? error.toString() : "status " + answer.statusCode());
            return error == null && answer.statusCode() == 429 ? "Too many reports right now. Try again later." : "Could not send it. Try again later.";
        }, Minecraft.getInstance());
    }

    private static void remember(String answer) {
        try {
            mod.saved.reports.add(JsonParser.parseString(answer).getAsJsonObject().get("id").getAsLong());
            if (mod.saved.reports.size() > MAX_ASKED) mod.saved.reports.remove(mod.saved.reports.iterator().next());
            mod.saved.save(mod.saveFile);
        } catch (RuntimeException e) {
            BlueprintMod.LOG.warn("The reports page gave no number: {}", e.toString());
        }
    }

    private static CompletableFuture<HttpResponse<String>> send(HttpRequest.Builder request) {
        if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        return client.sendAsync(request.timeout(Duration.ofSeconds(15)).header("User-Agent", "factory-blueprints").build(), HttpResponse.BodyHandlers.ofString());
    }
}
