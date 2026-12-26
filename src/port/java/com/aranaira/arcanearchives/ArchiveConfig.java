package com.aranaira.arcanearchives;
import net.minecraftforge.common.ForgeConfigSpec;
/** Defaults are taken from the pinned ServerSideConfig, not from outdated guide text. */
public final class ArchiveConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue RESONATOR_LIMIT,RESONATOR_TICKS,CHEST_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue SOUNDS,MANIFEST_PRESENCE,BOOK_BOOKSHELF,BOOK_RESONATOR;
    public static final ForgeConfigSpec.ConfigValue<java.util.List<? extends String>> MUNCHSTONE_FOODS;
    /** The list every config file was written with before foods became datapack files. Unedited copies are not a choice. */
    private static final java.util.List<String> OLD_FOODS=java.util.List.of("#minecraft:logs,4","#minecraft:leaves,2","#minecraft:saplings,2","#minecraft:flowers,2","#minecraft:crops,4",
            "minecraft:hay_block,15","minecraft:melon,15","minecraft:pumpkin,15","minecraft:jack_o_lantern,16","minecraft:brown_mushroom_block,8","minecraft:red_mushroom_block,8",
            "minecraft:brown_mushroom,4","minecraft:red_mushroom,4","minecraft:nether_wart_block,15","minecraft:chorus_flower,6","minecraft:chorus_plant,6","minecraft:cactus,6",
            "minecraft:cocoa,4","minecraft:dead_bush,2","minecraft:pumpkin_stem,4","minecraft:melon_stem,4","minecraft:sugar_cane,4","minecraft:short_grass,1","minecraft:grass,1",
            "minecraft:tall_grass,2","minecraft:large_fern,2","minecraft:vine,2","minecraft:lily_pad,4");
    static java.util.List<? extends String> ownFoods(){var list=MUNCHSTONE_FOODS.get();return list.equals(OLD_FOODS)?java.util.List.of():list;}
    static{
        ForgeConfigSpec.Builder b=new ForgeConfigSpec.Builder();
        RESONATOR_LIMIT=b.comment("Maximum resonators in one shared archive network.").defineInRange("resonatorLimit",3,1,1024);
        RESONATOR_TICKS=b.comment("Online-owner ticks required to grow one raw quartz cluster.").defineInRange("resonatorTicks",6000,1,12000000);
        CHEST_MULTIPLIER=b.comment("Multiplier on each Radiant Chest slot's normal stack size. Existing over-capacity contents are retained.").defineInRange("chestMultiplier",4,1,8);
        MANIFEST_PRESENCE=b.comment("Require a Manifest in the player's inventory for its key binding.").define("manifestPresence",true);
        BOOK_BOOKSHELF=b.define("bookFromBookshelf",true);BOOK_RESONATOR=b.define("bookFromResonator",true);
        MUNCHSTONE_FOODS=b.comment("Leave empty to use the munchstone datapack files. Entries here replace the built-in food list on this server.",
                    "Each entry is a block or #block_tag and the food restored, such as \"minecraft:melon,15\".")
                .defineListAllowEmpty("munchstoneFoods",java.util.List.of(),v->v instanceof String text&&text.matches("#?[a-z0-9_.-]+:[a-z0-9_./-]+,\\s*[1-9][0-9]*"));
        SOUNDS=b.define("sounds",true);SPEC=b.build();
    }
}
