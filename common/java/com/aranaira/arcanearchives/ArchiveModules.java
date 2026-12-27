package com.aranaira.arcanearchives;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Startup switches for the mod's own features and for the optional integrations, read once from
 * config/arcanearchives-startup.toml before anything is registered. A switch that is off registers
 * nothing for that group. Every switch is on by default.
 */
public final class ArchiveModules {
    public static final String FILE = "arcanearchives-startup.toml";
    private static final String[][] FEATURES = {
            {"arsenal", "Arcane Gems and the Gem Socket"},
            {"resonator", "Radiant Resonator and Raw Radiant Quartz clusters. Raw Radiant Quartz then needs another source"},
            {"brazier", "Brazier of Hoarding"},
            {"manifest", "Manifest, Lectern Manifest and Monitoring Crystal"},
            {"trove_tank", "Radiant Trove, Radiant Tank, their upgrade screen and the Radiant Key"},
            {"devouring_charm", "Devouring Charm"},
            {"amphora", "Radiant Amphora. It also needs trove_tank"}};
    /** Blocks and items outside the always-present core, with the group that owns each. Gems are added below. */
    private static final Map<String, String> OWNERS = new LinkedHashMap<>(Map.ofEntries(
            Map.entry("gemsocket", "arsenal"), Map.entry("fake_air", "arsenal"),
            Map.entry("radiant_resonator", "resonator"), Map.entry("raw_quartz_cluster", "resonator"),
            Map.entry("brazier_of_hoarding", "brazier"), Map.entry("manifest", "manifest"),
            Map.entry("lectern_manifest", "manifest"), Map.entry("monitoring_crystal", "manifest"),
            Map.entry("radiant_trove", "trove_tank"), Map.entry("radiant_tank", "trove_tank"),
            Map.entry("radiant_key", "trove_tank"), Map.entry("devouring_charm", "devouring_charm"),
            Map.entry("radiant_amphora", "amphora")));
    static { for (String gem : GemDefinitions.ALL.keySet()) OWNERS.put(gem, "arsenal"); }
    private static final String[][] COMPAT = {
            {"jei", "JEI recipe categories, recipe transfer and search sync"},
            {"emi", "EMI recipe categories"},
            {"jade", "Jade storage tooltips"},
            {"theoneprobe", "The One Probe storage tooltips"},
            {"curios", "Gem Sockets worn in a Curios slot"},
            {"patchouli", "Opening the guide in Patchouli instead of the built-in reader"},
            {"crafttweaker", "CraftTweaker scripts for Gemcutter's Table recipes"},
            {"botania", "Rivertear filling a Petal Apothecary"},
            {"thaumaturge", "Thaumaturge interactions with Raw Radiant Quartz and the Brazier"},
            {"automagia", "Automagia requisition orders from the Gemcutter's Table"},
            {"sophisticatedstorage", "Reading Sophisticated Storage controllers as one network"}};
    /** Settings that belong in arcanearchives-common.toml, with their defaults. */
    private static final Map<String, String> SHARED = Map.of("enableArsenal", "true", "resonatorCompleteSound", "true",
            "resonatorTickingSound", "true", "resonatorTickVolume", "0.15", "brazierPickupSound", "true");
    private static final Map<String, Boolean> VALUES = load();
    public static final boolean JEI = on("jei"), EMI = on("emi"), JADE = on("jade"), THEONEPROBE = on("theoneprobe"),
            CURIOS = on("curios"), PATCHOULI = on("patchouli"), CRAFTTWEAKER = on("crafttweaker"), BOTANIA = on("botania"),
            THAUMATURGE = on("thaumaturge"), AUTOMAGIA = on("automagia"), SOPHISTICATEDSTORAGE = on("sophisticatedstorage");
    public static final boolean ARSENAL = on("arsenal"), RESONATOR = on("resonator"), BRAZIER = on("brazier"), MANIFEST = on("manifest"),
            TROVE_TANK = on("trove_tank"), DEVOURING_CHARM = on("devouring_charm"), AMPHORA = on("amphora");

    private ArchiveModules() {}

    public static boolean on(String group) {
        return VALUES.getOrDefault(group, true) && (!group.equals("amphora") || VALUES.getOrDefault("trove_tank", true));
    }

    public static List<String> features() { return java.util.Arrays.stream(FEATURES).map(feature -> feature[0]).toList(); }

    /** Whether one of this mod's blocks or items exists in this game. */
    public static boolean has(String name) { return !OWNERS.containsKey(name) || on(OWNERS.get(name)); }

    /** Whether an id names something of ours that a switched off group left out. A bare path is ours. */
    public static boolean omitted(String id) {
        if (id.startsWith("arcanearchives:")) id = id.substring(15);
        return id.indexOf(':') < 0 && !has(id);
    }

    private static System.Logger log() { return System.getLogger("ArcaneArchives"); }

    /** The network version. Two sides with different groups have different item ids, so they must not connect. */
    public static String protocol() {
        List<String> off = features().stream().filter(group -> !on(group)).toList();
        return off.isEmpty() ? "6" : "6 with these groups off in " + FILE + ": " + String.join(", ", off);
    }

    private static Map<String, Boolean> load() {
        Path file;
        try {
            file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve(FILE);
        } catch (RuntimeException | LinkageError unavailable) {
            return new LinkedHashMap<>();
        }
        Map<String, Boolean> values = read(file);
        List<String> off = new ArrayList<>();
        for (String[] group : all()) if (!values.getOrDefault(group[0], true)) off.add(group[0]);
        if (!off.isEmpty()) log().log(System.Logger.Level.INFO, "Arcane Archives groups switched off: " + String.join(", ", off));
        return values;
    }

    /**
     * Reads the switches and adds the missing ones to the file. A file with a mistyped value is left as it is,
     * and a file that is replaced is backed up beside it first.
     */
    public static Map<String, Boolean> read(Path file) {
        Map<String, Boolean> values = new LinkedHashMap<>();
        try {
            boolean exists = Files.isRegularFile(file);
            List<String> lines = exists ? Files.readAllLines(file, StandardCharsets.UTF_8) : List.of();
            Map<String, String> found = settings(lines), shared = new LinkedHashMap<>();
            boolean mistyped = false;
            for (var entry : found.entrySet()) {
                String key = entry.getKey().toLowerCase(Locale.ROOT);
                if (SHARED.containsKey(entry.getKey())) { shared.put(entry.getKey(), entry.getValue()); continue; }
                if (all().stream().noneMatch(group -> group[0].equals(key))) {
                    log().log(System.Logger.Level.WARNING, "Unknown setting " + entry.getKey() + " in " + FILE);
                    continue;
                }
                switch (entry.getValue().toLowerCase(Locale.ROOT)) {
                    case "true", "on", "yes" -> values.put(key, true);
                    case "false", "off", "no" -> values.put(key, false);
                    default -> {
                        mistyped = true;
                        log().log(System.Logger.Level.WARNING, key + " in " + FILE + " stays on: \"" + entry.getValue() + "\" is not true or false");
                    }
                }
            }
            if (!exists) {
                write(file, values);
                return values;
            }
            // Minecraft 26.3 builds before port.13 kept the Arsenal and sound settings in this file.
            if (!shared.isEmpty()) moveSharedSettings(shared, file.resolveSibling("arcanearchives-common.toml"));
            boolean complete = all().stream().allMatch(group -> values.containsKey(group[0]));
            if (mistyped) {
                if (!shared.isEmpty()) {
                    backup(file);
                    Files.write(file, lines.stream().filter(line -> !SHARED.containsKey(key(line))).toList(), StandardCharsets.UTF_8);
                }
            } else if (!complete || !shared.isEmpty()) {
                backup(file);
                write(file, values);
            }
        } catch (IOException failure) {
            log().log(System.Logger.Level.WARNING, "Could not read or update " + file, failure);
        }
        return values;
    }

    /** The key of a "key = value" line, or an empty text for any other line. */
    private static String key(String line) {
        String text = line.strip();
        int eq = text.indexOf('=');
        return eq <= 0 || text.startsWith("#") || text.startsWith("[") ? "" : text.substring(0, eq).strip();
    }

    private static Map<String, String> settings(List<String> lines) {
        Map<String, String> found = new LinkedHashMap<>();
        for (String raw : lines) {
            String line = raw.startsWith("\uFEFF") ? raw.substring(1) : raw, key = key(line);
            if (key.isEmpty()) continue;
            String value = line.substring(line.indexOf('=') + 1);
            int hash = value.indexOf('#');
            if (hash >= 0) value = value.substring(0, hash);
            value = value.strip();
            if (value.length() > 1 && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'")))
                value = value.substring(1, value.length() - 1).strip();
            found.put(key, value);
        }
        return found;
    }

    /** Moves settings into the common file. A value that was changed from its default there is kept. */
    private static void moveSharedSettings(Map<String, String> shared, Path common) throws IOException {
        boolean exists = Files.isRegularFile(common);
        List<String> lines = new ArrayList<>(exists ? Files.readAllLines(common, StandardCharsets.UTF_8) : List.of());
        Map<String, String> present = settings(lines);
        boolean changed = false;
        for (var entry : shared.entrySet()) {
            String key = entry.getKey(), value = entry.getValue(), current = present.get(key);
            if (!valid(key, value)) {
                log().log(System.Logger.Level.WARNING, "Did not move " + key + " to " + common.getFileName() + ": \"" + value + "\" is not a valid value");
            } else if (current == null) {
                lines.add(key + " = " + value);
                changed = true;
            } else if (!same(key, current, value)) {
                if (same(key, current, SHARED.get(key))) {
                    lines.replaceAll(line -> key(line).equals(key) ? key + " = " + value : line);
                    changed = true;
                } else log().log(System.Logger.Level.WARNING, "Kept " + key + " = " + current + " in " + common.getFileName() + " instead of " + value + " from " + FILE);
            }
        }
        if (!changed) return;
        if (exists) backup(common);
        else Files.createDirectories(common.getParent());
        Files.write(common, lines, StandardCharsets.UTF_8);
    }

    private static boolean valid(String key, String value) {
        if (!key.equals("resonatorTickVolume")) return value.equals("true") || value.equals("false");
        try {
            return Double.parseDouble(value) >= 0 && Double.parseDouble(value) <= 1;
        } catch (NumberFormatException wrong) {
            return false;
        }
    }

    private static boolean same(String key, String a, String b) {
        return a.equals(b) || key.equals("resonatorTickVolume") && valid(key, a) && valid(key, b) && Double.parseDouble(a) == Double.parseDouble(b);
    }

    private static void backup(Path file) throws IOException {
        for (int number = 1; ; number++) {
            Path copy = file.resolveSibling(file.getFileName() + "." + number + ".bak");
            if (Files.exists(copy)) continue;
            Files.copy(file, copy);
            log().log(System.Logger.Level.INFO, "Updated " + file.getFileName() + ". The previous file is " + copy.getFileName());
            return;
        }
    }

    private static List<String[]> all() {
        List<String[]> groups = new ArrayList<>(List.of(FEATURES));
        groups.addAll(List.of(COMPAT));
        return groups;
    }

    private static void write(Path file, Map<String, Boolean> values) throws IOException {
        StringBuilder out = new StringBuilder();
        out.append("# Arcane Archives startup switches. Restart the game after changing them.\n");
        out.append("# The server and every client need the same feature switches.\n");
        out.append("# Recipes, gem charges and other data are changed with datapacks instead.\n\n");
        out.append("# Each feature switch covers one group of blocks and items. Off registers none of them.\n");
        out.append("# WARNING: blocks and items of a group that is off are deleted from worlds that already have them.\n");
        out.append("# Items stored in a Radiant Chest, Trove or Tank are kept and return when the group is on again.\n");
        out.append("# To hide gems in an existing world and keep the saved ones, use enableArsenal in arcanearchives-common.toml.\n\n[features]\n");
        section(out, FEATURES, values);
        out.append("# Each switch below turns one optional integration on or off. It has no effect while that mod is not installed.\n\n[compat]\n");
        section(out, COMPAT, values);
        Files.createDirectories(file.getParent());
        Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
    }

    private static void section(StringBuilder out, String[][] groups, Map<String, Boolean> values) {
        for (String[] group : groups) {
            out.append("# ").append(group[1]).append('\n');
            out.append(group[0]).append(" = ").append(values.getOrDefault(group[0], true)).append("\n\n");
        }
    }
}
