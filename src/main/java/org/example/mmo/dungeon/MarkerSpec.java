package org.example.mmo.dungeon;

import org.example.mmo.dungeon.DungeonTuning.Range;
import org.example.mmo.loot.LootTuning;
import org.example.mmo.mob.MobRegistry;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a marker sign means (design §3). The first line is the kind in brackets; the next lines are words,
 * read as one stream (a setting may run over two lines). A sign whose first line is not in brackets is
 * decoration: it is kept in the run.
 *
 * <pre>
 * [mob]      gregane 2-3                       2 to 3 Grégane, once, when the group walks in
 * [mob]      rampant 2 / repete 15s max 6 / rayon 5   2 every 15 s, 6 alive at most, within 5 blocks
 *            … source cuve1                    stops for good when the source "cuve1" is destroyed
 * [coffre]   caverne_salle  (or cat/table)      a chest rolled from butin/ (category "donjon" by default)
 * [gardien]  sunken_guardian                   the Guardian: its death is the victory
 * [source]   poche_ichon / nom cuve1           a destructible source (kinds in donjons/sources.json5)
 * [piege]    claqueur | bulbe                  a symbiote trap (DungeonTraps)
 * [ancre]    coeur | noeud                     a spot of the Guardian's fight (the heart it anchors to, a Nœud)
 * [bassin]   ichon [source cuve1]              the liquid next to the sign is a basin to fill vials from (DungeonBasins)
 * [cadavre]  [monstre|aventurier|marchand]     maybe a searchable corpse, of that kind or drawn (DungeonCorpses)
 * </pre>
 * Accents and case do not matter ({@code [Piège]}, {@code Répète}).
 */
sealed interface MarkerSpec {

    enum SpawnMode { UNIQUE, REPETE }

    record Mob(String mob, Range count, SpawnMode mode, int intervalSeconds, int max, double radius, String source) implements MarkerSpec {}

    record Chest(String category, String table) implements MarkerSpec {}

    record Guardian(String mob) implements MarkerSpec {}

    record Source(String kind, String name) implements MarkerSpec {}

    /** The symbiote traps of the lore: a jaw in the floor, an acid pustule on a wall or ceiling. */
    enum TrapKind { CLAQUEUR, BULBE }

    record Trap(TrapKind kind) implements MarkerSpec {}

    /** Spots of the Guardian's fight (design gardien §8): where it anchors in front of the heart, where its Nœuds grow. */
    enum AnchorKind { COEUR, NOEUD }

    record Anchor(AnchorKind kind) implements MarkerSpec {}

    /** A basin of {@code liquid} (the liquid connected to the sign); fed by the source {@code source}, or the room's. */
    record Basin(String liquid, String source) implements MarkerSpec {}

    /** A spot for a searchable corpse; {@code kind} null = drawn by the run. */
    record Corpse(DungeonTuning.CorpseKind kind) implements MarkerSpec {}

    /** A bracketed first line that could not be read. */
    record Invalid(String problem) implements MarkerSpec {}

    /** @param warnings words that were not understood (the marker still works) */
    record Parsed(MarkerSpec spec, List<String> warnings) {}

    /** @return null for a plain decorative sign (first line not in brackets) */
    static Parsed parse(List<String> lines) {
        if (lines.isEmpty()) return null;
        String head = fold(lines.getFirst().trim());
        if (!head.startsWith("[") || !head.contains("]")) return null;
        String kind = head.substring(1, head.indexOf(']')).trim();
        List<String> words = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) words.addAll(Arrays.asList(fold(lines.get(i)).trim().split("\\s+")));
        words.removeIf(String::isBlank);
        List<String> warnings = new ArrayList<>();
        DungeonTuning.MarkerDefaults d = DungeonTuning.get().markers;
        MarkerSpec spec = switch (kind) {
            case "mob", "monstre" -> mob(words, warnings, d);
            case "coffre" -> {
                if (words.isEmpty()) yield new Invalid("[coffre] sans table (2e ligne : le nom d'une table de config/butin/tables/)");
                String t = words.getFirst();
                int slash = t.indexOf('/');
                extra(words, 1, warnings);
                yield slash > 0 ? new Chest(t.substring(0, slash), t.substring(slash + 1)) : new Chest(d.chestCategory, t);
            }
            case "gardien" -> {
                if (words.isEmpty()) yield new Invalid("[gardien] sans monstre (2e ligne : l'id du monstre)");
                extra(words, 1, warnings);
                yield new Guardian(words.getFirst());
            }
            case "source" -> {
                if (words.isEmpty()) yield new Invalid("[source] sans type (2e ligne : un type de config/donjons/sources.json5)");
                String name = words.getFirst();
                int i = 1;
                List<String> rest = new ArrayList<>();
                while (i < words.size()) {
                    if (words.get(i).equals("nom") && i + 1 < words.size()) {
                        name = words.get(i + 1);
                        i += 2;
                    } else rest.add(words.get(i++));
                }
                if (!rest.isEmpty()) warnings.add("mots ignorés : " + String.join(" ", rest));
                yield new Source(words.getFirst(), name);
            }
            case "piege" -> {
                if (words.isEmpty()) yield new Invalid("[piege] sans type (claqueur, bulbe)");
                if (words.size() > 1) warnings.add("mots ignorés : " + String.join(" ", words.subList(1, words.size())));
                yield switch (words.getFirst()) {
                    case "claqueur" -> new Trap(TrapKind.CLAQUEUR);
                    case "bulbe", "bulbe_aigre" -> new Trap(TrapKind.BULBE);
                    default -> new Invalid("piège inconnu : " + words.getFirst() + " (claqueur, bulbe)");
                };
            }
            case "ancre" -> {
                if (words.isEmpty()) yield new Invalid("[ancre] sans type (coeur, noeud)");
                if (words.size() > 1) warnings.add("mots ignorés : " + String.join(" ", words.subList(1, words.size())));
                yield switch (words.getFirst()) {
                    case "coeur" -> new Anchor(AnchorKind.COEUR);
                    case "noeud" -> new Anchor(AnchorKind.NOEUD);
                    default -> new Invalid("ancre inconnue : " + words.getFirst() + " (coeur, noeud)");
                };
            }
            case "bassin" -> {
                if (words.isEmpty()) yield new Invalid("[bassin] sans liquide (2e ligne : un liquide de config/donjons/bassins.json5, ex. ichon)");
                String source = null;
                List<String> rest = new ArrayList<>();
                for (int i = 1; i < words.size(); i++) {
                    if (words.get(i).equals("source") && i + 1 < words.size()) source = words.get(++i);
                    else rest.add(words.get(i));
                }
                if (!rest.isEmpty()) warnings.add("mots ignorés : " + String.join(" ", rest));
                yield new Basin(words.getFirst(), source);
            }
            case "cadavre" -> {
                if (words.isEmpty()) yield new Corpse(null);
                extra(words, 1, warnings);
                yield switch (words.getFirst()) {
                    case "monstre" -> new Corpse(DungeonTuning.CorpseKind.MONSTRE);
                    case "aventurier" -> new Corpse(DungeonTuning.CorpseKind.AVENTURIER);
                    case "marchand" -> new Corpse(DungeonTuning.CorpseKind.MARCHAND);
                    default -> new Invalid("cadavre inconnu : " + words.getFirst() + " (monstre, aventurier, marchand, ou rien)");
                };
            }
            default -> new Invalid("type de panneau inconnu : [" + kind + "] (mob, coffre, gardien, source, piege, ancre, bassin, cadavre)");
        };
        return new Parsed(spec, warnings);
    }

    private static MarkerSpec mob(List<String> words, List<String> warnings, DungeonTuning.MarkerDefaults d) {
        if (words.isEmpty()) return new Invalid("[mob] sans monstre (2e ligne : l'id du monstre, puis le nombre)");
        String mob = words.getFirst();
        int i = 1;
        Range count = new Range(1, 1);
        if (i < words.size() && words.get(i).matches("\\d+(-\\d+)?")) count = Range.of(words.get(i++), 1);
        SpawnMode mode = SpawnMode.UNIQUE;
        int interval = d.repeatSeconds, max = d.repeatMax;
        double radius = -1;
        String source = null;
        List<String> ignored = new ArrayList<>();
        while (i < words.size()) {
            String w = words.get(i++);
            String next = i < words.size() ? words.get(i) : null;
            switch (w) {
                case "unique" -> mode = SpawnMode.UNIQUE;
                case "repete", "repeat" -> {
                    mode = SpawnMode.REPETE;
                    if (next != null && next.matches("\\d+s?")) {
                        interval = Integer.parseInt(next.replace("s", ""));
                        i++;
                    }
                }
                case "max" -> {
                    if (next != null && next.matches("\\d+")) {
                        max = Integer.parseInt(next);
                        i++;
                    } else ignored.add(w);
                }
                case "rayon" -> {
                    if (next != null && next.matches("\\d+([.,]\\d+)?")) {
                        radius = Double.parseDouble(next.replace(',', '.'));
                        i++;
                    } else ignored.add(w);
                }
                case "source" -> {
                    if (next != null) {
                        source = next;
                        i++;
                    } else ignored.add(w);
                }
                default -> ignored.add(w);
            }
        }
        if (!ignored.isEmpty()) warnings.add("mots ignorés : " + String.join(" ", ignored));
        if (source != null && mode == SpawnMode.UNIQUE) warnings.add("« source » ne sert qu'en repete");
        if (radius < 0) radius = mode == SpawnMode.REPETE ? d.repeatRadius : d.uniqueRadius;
        return new Mob(mob, count, mode, Math.max(1, interval), Math.max(1, max), Math.max(0, radius), source);
    }

    private static void extra(List<String> words, int from, List<String> warnings) {
        if (words.size() > from) warnings.add("mots ignorés : " + String.join(" ", words.subList(from, words.size())));
    }

    /** Lower case, accents removed. */
    static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** What is wrong against the registries (unknown mob, table, source kind), or null. */
    static String problem(MarkerSpec spec) {
        return switch (spec) {
            case Mob m -> MobRegistry.get(m.mob()) == null ? "monstre inconnu : " + m.mob() : null;
            case Guardian g -> MobRegistry.get(g.mob()) == null ? "monstre inconnu : " + g.mob() : null;
            case Chest c -> LootTuning.get().table(c.category(), c.table()) == null
                    ? "table de butin inconnue : " + c.category() + " > " + c.table() : null;
            case Source s -> DungeonTuning.get().source(s.kind()) == null ? "type de source inconnu : " + s.kind() : null;
            case Trap t -> null;
            case Anchor a -> null;
            case Corpse c -> {
                String table = DungeonTuning.get().stomach.table(c.kind() != null ? c.kind() : DungeonTuning.CorpseKind.MONSTRE);
                String cat = DungeonTuning.get().markers.chestCategory;
                yield LootTuning.get().table(cat, table) == null ? "table de butin inconnue : " + cat + " > " + table : null;
            }
            case Basin b -> DungeonTuning.get().basin(b.liquid()) == null ? "bassin inconnu : " + b.liquid() + " (config/donjons/bassins.json5)"
                    : org.example.mmo.alchemy.AlchemyTuning.get().liquid(b.liquid()) == null ? "liquide inconnu : " + b.liquid() + " (config/alchimie/liquides.json5)" : null;
            case Invalid inv -> inv.problem();
        };
    }

    /** Short French description, for reports. */
    static String describe(MarkerSpec spec) {
        return switch (spec) {
            case Mob m -> m.count().min() + (m.count().max() != m.count().min() ? "-" + m.count().max() : "") + " " + m.mob()
                    + (m.mode() == SpawnMode.REPETE ? " toutes les " + m.intervalSeconds() + " s, " + m.max() + " max" : " (une fois)")
                    + ", rayon " + DungeonTuning.number(m.radius()) + (m.source() != null ? ", source " + m.source() : "");
            case Chest c -> "coffre " + c.category() + " > " + c.table();
            case Guardian g -> "gardien " + g.mob();
            case Source s -> "source " + s.kind() + " « " + s.name() + " »";
            case Trap t -> t.kind() == TrapKind.CLAQUEUR ? "piège : Claqueur (au sol)" : "piège : Bulbe Aigre (un bloc de miel à la place du panneau)";
            case Anchor a -> a.kind() == AnchorKind.COEUR ? "ancre : le Cœur (le Gardien s'y ancre en phase 2)" : "ancre : un Nœud de chair (phase 2 du Gardien)";
            case Basin b -> "bassin de " + b.liquid() + (b.source() != null ? ", nourri par la source « " + b.source() + " »" : "") + " (le liquide relié au panneau)";
            case Corpse c -> "cadavre à fouiller (" + (c.kind() == null ? "monstre, aventurier ou marchand, au hasard" : c.kind().name().toLowerCase()) + ")";
            case Invalid inv -> "illisible";
        };
    }
}
