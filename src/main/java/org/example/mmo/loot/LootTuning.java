package org.example.mmo.loot;

import org.example.config.Comment;
import org.example.config.ConfigFile;
import org.example.config.ConfigFolder;
import org.example.config.ConfigService;
import org.example.mmo.item.datas.Category;
import org.example.mmo.item.datas.Rarity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loot tables by rarity, loaded from {@code config/butin/} and reloadable with
 * {@code /reloadconfig}. Design: {@code docs/design/butin.md}. Tables are filed by category (who uses
 * them: {@code arene}, later {@code coffre}, {@code boss}…) and name; each table is a list of draws.
 */
@Comment("""
        Le butin par rareté (fiche docs/design/butin.md). Modifie, sauvegarde, puis /reloadconfig.
        Teste une table sans jouer : /butin simuler <catégorie> <table> [palier] [tirages], /butin tirer <catégorie> <table> [palier].
        Ce fichier est régénéré au chargement : garde les valeurs, mais tes propres commentaires seront écrasés.""")
public final class LootTuning {

    public enum DrawKind { ARGENT, CERCLE, OBJET }

    public enum RouletteMode { COFFRE, AUCUNE }

    public static final class Money {
        @Comment("Montant au premier palier, en pièces de cuivre (100 PC = 1 PA, 10 000 PC = 1 PO).")
        public long baseCopper = 3_000;
        @Comment("Multiplicateur à chaque palier (1.4 = +40 % par palier, cumulé).")
        public double growthPerTier = 1.4;
        @Comment("Incertitude : 0.25 = le montant varie de -25 % à +25 %.")
        public double margin = 0.25;
    }

    public static final class Draw {
        @Comment("ARGENT, CERCLE ou OBJET.")
        public DrawKind type = DrawKind.OBJET;
        @Comment("Chance (en %) que ce tirage donne quelque chose (100 = garanti).")
        public double chance = 100;
        @Comment("Nombre de fois que ce tirage est lancé.")
        public int count = 1;
        @Comment("ARGENT seulement : base × croissance^palier, à plus ou moins la marge.")
        public Money money;
        @Comment("OBJET : catégories d'objets du pool (MATERIAL, AMMO, WEAPON, ARMOR, RESOURCE, MISC...). Les Cercles n'en ont pas besoin.")
        public List<Category> itemCategories;
        @Comment("CERCLE / OBJET, facultatif : liste précise d'ids qui remplace le pool automatique (un seul id = drop fixe).")
        public List<String> items;
        @Comment("CERCLE / OBJET, facultatif : ids retirés du pool (comme pour /giveitem).")
        public List<String> excluded;
        @Comment("OBJET, facultatif : les fioles tirées arrivent pleines de ce liquide (« soin »).")
        public String liquid;

        public Draw() {}

        static Draw money(double chance, Money money) {
            Draw d = new Draw();
            d.type = DrawKind.ARGENT;
            d.chance = chance;
            d.money = money;
            return d;
        }

        static Draw circle(double chance) {
            Draw d = new Draw();
            d.type = DrawKind.CERCLE;
            d.chance = chance;
            return d;
        }

        /** A fixed vial, filled with {@code liquid}. */
        static Draw vial(double chance, String vialId, String liquid) {
            Draw d = new Draw();
            d.chance = chance;
            d.items = new ArrayList<>(List.of(vialId));
            d.liquid = liquid;
            return d;
        }

        static Draw item(double chance, List<Category> categories, List<String> excluded) {
            Draw d = new Draw();
            d.chance = chance;
            d.itemCategories = new ArrayList<>(categories);
            d.excluded = new ArrayList<>(excluded);
            return d;
        }
    }

    /** One possible filler stack of a searched chest. */
    public static final class FillerItem {
        @Comment("Id de l'objet (comme pour /giveitem) ; « fiole@liquide » pour une fiole pleine (« petite_fiole@soin »).")
        public String id;
        @Comment("Poids : plus il est haut, plus l'objet sort souvent (relatif aux autres).")
        public double weight = 1;
        @Comment("Quantité d'une pile, \"min-max\" ou un nombre.")
        public String amount = "1";

        public FillerItem() {}

        FillerItem(String id, double weight, String amount) {
            this.id = id;
            this.weight = weight;
            this.amount = amount;
        }
    }

    /** What pads a searched chest around the real loot (design butin §9 bis). */
    public static final class Filler {
        @Comment("Nombre de piles de remplissage dans le coffre, \"min-max\" ou un nombre.")
        public String stacks = "3-6";
        @Comment("Les objets possibles, tirés au poids.")
        public List<FillerItem> items = new ArrayList<>();

        public Filler() {}
    }

    public static final class LootTable {
        @Comment("""
                Chances de rareté (en %), tirées en cascade du haut vers le bas : MYTHIC, puis LEGENDARY, EPIC, RARE, UNCOMMON.
                La première qui réussit l'emporte ; si aucune ne passe, c'est COMMON. Toutes sont multipliées par la chance du palier :
                quand UNCOMMON dépasse 100 %, il devient le plancher, puis RARE, etc.""")
        public Map<Rarity, Double> rarityChances = defaultRarityChances();
        @Comment("Multiplicateur de chance à chaque palier (1.6 = ×1,6 par palier, cumulé : ×1 · ×1,6 · ×2,6 · ×4,1 · ×6,6 · ×10,5... ; 1 = pas de croissance).")
        public double luckGrowthPerTier = 1.6;
        @Comment("""
                Combien d'exemplaires sortent d'un coup, "min-max" ou un nombre fixe. Clé en MAJUSCULES = une catégorie d'objet
                (AMMO, MATERIAL...), clé en minuscules = l'id d'un objet, qui l'emporte sur sa catégorie. Ce qui n'est pas listé sort à 1.""")
        public Map<String, String> quantities = defaultQuantities();
        @Comment("Multiplicateur de quantité à chaque palier (1.2 = +20 % par palier, cumulé ; 1 = pas de croissance).")
        public double quantityGrowthPerTier = 1.2;
        @Comment("Les tirages de la table, lancés l'un après l'autre.")
        public List<Draw> draws = new ArrayList<>();
        @Comment("""
                Facultatif, pour les coffres fouillés (donjons) : le remplissage posé au hasard autour du butin,
                des objets un peu nuls mais parfois utiles. Sans lui, le coffre ne contient que le tirage.""")
        public Filler filler;
    }

    public static final class Roulette {
        @Comment("COFFRE = roulette animée dans un coffre à chaque récompense ; AUCUNE = résultat direct.")
        public RouletteMode mode = RouletteMode.COFFRE;
        @Comment("Nombre de cases qui défilent avant l'arrêt.")
        public int spinSteps = 24;
        @Comment("Délai (en ticks, 20 = 1 s) entre les deux dernières cases : le défilement ralentit jusque-là.")
        public int slowestStepTicks = 6;
        @Comment("Temps (en ticks) pendant lequel chaque résultat reste affiché.")
        public int holdTicks = 20;
    }

    @Comment("La roulette qui montre les possibilités puis le résultat. Échap la passe, la récompense est gardée.")
    @ConfigFile("roulette")
    public Roulette roulette = new Roulette();

    @Comment("""
            Une table de butin. Elle est rangée par catégorie (le dossier : qui s'en sert) puis par nom (le fichier).
            Ajoute un fichier, /reloadconfig, et la table est tout de suite testable avec /butin simuler <catégorie> <table>.""")
    @ConfigFolder(value = "tables", depth = 2)
    public Map<String, Map<String, LootTable>> categories = defaultCategories();

    /** The table {@code category > name}, or null when it does not exist. */
    public LootTable table(String category, String name) {
        Map<String, LootTable> tables = categories == null ? null : categories.get(category);
        return tables == null ? null : tables.get(name);
    }

    private static Map<Rarity, Double> defaultRarityChances() {
        Map<Rarity, Double> m = new LinkedHashMap<>();
        m.put(Rarity.MYTHIC, 0.005);
        m.put(Rarity.LEGENDARY, 0.05);
        m.put(Rarity.EPIC, 0.5);
        m.put(Rarity.RARE, 5.0);
        m.put(Rarity.UNCOMMON, 25.0);
        return m;
    }

    private static Map<String, String> defaultQuantities() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("AMMO", "8-16");
        m.put("MATERIAL", "1-3");
        return m;
    }

    private static Map<String, Map<String, LootTable>> defaultCategories() {
        LootTable wave = new LootTable();
        wave.draws.add(Draw.money(100, new Money()));
        wave.draws.add(Draw.circle(30));
        wave.draws.add(Draw.item(60, List.of(Category.MATERIAL, Category.AMMO, Category.WEAPON, Category.ARMOR),
                List.of("admin_slayer")));
        Map<String, LootTable> arena = new LinkedHashMap<>();
        arena.put("vague", wave);
        Map<String, Map<String, LootTable>> m = new LinkedHashMap<>();
        m.put("arene", arena);
        m.put("donjon", defaultDungeonTables());
        return m;
    }

    /** Chests of dungeon rooms ({@code [coffre]} signs, design-donjon §3) and the Cœur's loot (§5). */
    private static Map<String, LootTable> defaultDungeonTables() {
        LootTable chest = new LootTable();
        Money money = new Money();
        money.baseCopper = 1500;
        chest.draws.add(Draw.money(100, money));
        chest.draws.add(Draw.item(60, List.of(Category.MATERIAL, Category.AMMO), List.of()));
        chest.draws.add(Draw.item(15, List.of(Category.WEAPON, Category.ARMOR), List.of("admin_slayer")));
        chest.draws.add(Draw.circle(10));
        chest.draws.add(Draw.item(25, List.of(Category.CONTAINER), List.of()));
        chest.draws.add(Draw.vial(30, "petite_fiole", "soin"));
        // The Cœur, rolled by each player when the Guardian falls (tier = run size): richer, a Circle guaranteed.
        LootTable heart = new LootTable();
        heart.rarityChances = new java.util.EnumMap<>(Map.of(Rarity.MYTHIC, 0.05, Rarity.LEGENDARY, 0.5, Rarity.EPIC, 3.0,
                Rarity.RARE, 15.0, Rarity.UNCOMMON, 50.0));
        Money heartMoney = new Money();
        heartMoney.baseCopper = 8000;
        heart.draws.add(Draw.money(100, heartMoney));
        heart.draws.add(Draw.circle(100));
        heart.draws.add(Draw.item(60, List.of(Category.WEAPON, Category.ARMOR), List.of("admin_slayer")));
        heart.draws.add(Draw.item(80, List.of(Category.MATERIAL, Category.AMMO), List.of()));
        heart.draws.add(Draw.circle(25));
        heart.draws.add(Draw.item(10, List.of(Category.SAC), List.of()));
        chest.filler = caverneFiller();
        Map<String, LootTable> dungeon = new LinkedHashMap<>();
        dungeon.put("caverne_salle", chest);
        dungeon.put("caverne_coeur", heart);
        dungeon.putAll(corpseTables());
        return dungeon;
    }

    /** The Estomac's corpses (design estomac §3): mostly junk, sometimes an adventurer's kit, rarely a merchant's goods. */
    private static Map<String, LootTable> corpseTables() {
        LootTable monster = new LootTable();
        monster.rarityChances = rarities(0, 0.005, 0.1, 0.8, 8);
        monster.draws.add(Draw.item(30, List.of(Category.MATERIAL), List.of()));
        monster.filler = corpseFiller("3-6");

        LootTable adventurer = new LootTable();
        adventurer.rarityChances = rarities(0.01, 0.3, 6, 35, 100);
        Money purse = new Money();
        purse.baseCopper = 2500;
        adventurer.draws.add(Draw.money(70, purse));
        adventurer.draws.add(Draw.item(100, List.of(Category.WEAPON, Category.ARMOR), List.of("admin_slayer")));
        adventurer.draws.add(Draw.item(60, List.of(Category.MATERIAL, Category.AMMO), List.of()));
        adventurer.draws.add(Draw.item(15, List.of(Category.CONTAINER), List.of()));
        adventurer.draws.add(Draw.vial(40, "petite_fiole", "soin"));
        adventurer.draws.add(Draw.item(5, List.of(Category.SAC), List.of()));
        adventurer.draws.add(Draw.circle(10));
        adventurer.filler = corpseFiller("2-4");

        LootTable merchant = new LootTable();
        merchant.rarityChances = rarities(0.3, 5, 30, 100, 100);
        merchant.luckGrowthPerTier = 1.4;
        Money till = new Money();
        till.baseCopper = 12000;
        merchant.draws.add(Draw.money(100, till));
        merchant.draws.add(Draw.item(100, List.of(Category.WEAPON, Category.ARMOR), List.of("admin_slayer")));
        merchant.draws.add(Draw.item(100, List.of(Category.MATERIAL), List.of()));
        merchant.draws.add(Draw.item(50, List.of(Category.CONTAINER), List.of()));
        merchant.draws.add(Draw.vial(100, "grande_fiole", "soin"));
        merchant.draws.add(Draw.item(25, List.of(Category.SAC), List.of()));
        merchant.draws.add(Draw.circle(30));
        merchant.filler = corpseFiller("2-4");

        Map<String, LootTable> m = new LinkedHashMap<>();
        m.put("cadavre_monstre", monster);
        m.put("cadavre_aventurier", adventurer);
        m.put("cadavre_marchand", merchant);
        return m;
    }

    private static Map<Rarity, Double> rarities(double mythic, double legendary, double epic, double rare, double uncommon) {
        Map<Rarity, Double> m = new LinkedHashMap<>();
        m.put(Rarity.MYTHIC, mythic);
        m.put(Rarity.LEGENDARY, legendary);
        m.put(Rarity.EPIC, epic);
        m.put(Rarity.RARE, rare);
        m.put(Rarity.UNCOMMON, uncommon);
        return m;
    }

    private static Filler corpseFiller(String stacks) {
        Filler f = new Filler();
        f.stacks = stacks;
        f.items.add(new FillerItem("os_ronge", 5, "1-4"));
        f.items.add(new FillerItem("fragment_chitine", 3, "1-4"));
        f.items.add(new FillerItem("dent_cariee", 3, "1-3"));
        f.items.add(new FillerItem("boucle_rouillee", 3, "1-2"));
        f.items.add(new FillerItem("croute_ichon", 1, "1-2"));
        return f;
    }

    private static Filler caverneFiller() {
        Filler f = new Filler();
        f.stacks = "3-6";
        f.items.add(new FillerItem("os_ronge", 4, "1-4"));
        f.items.add(new FillerItem("fragment_chitine", 4, "1-5"));
        f.items.add(new FillerItem("dent_cariee", 2, "1-2"));
        f.items.add(new FillerItem("boucle_rouillee", 2, "1-3"));
        f.items.add(new FillerItem("croute_ichon", 3, "1-4"));
        f.items.add(new FillerItem("steel_arrow_bundle", 2, "2-6"));
        f.items.add(new FillerItem("mystic_essence", 1, "1-3"));
        f.items.add(new FillerItem("wolf_fang", 1, "1-2"));
        f.items.add(new FillerItem("petite_fiole", 2, "1-2"));
        return f;
    }

    private static volatile LootTuning current = new LootTuning();

    public static LootTuning get() {
        return current;
    }

    public static void init() {
        ConfigService.register("butin", LootTuning.class, tuning -> current = tuning);
    }
}
