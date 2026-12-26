package com.aranaira.arcanearchives;
import net.minecraft.network.chat.*;

/** Translatable text shown to players. Every key is in en_us.json. */
public final class ArchiveText {
    public static MutableComponent of(String key,Object... values){return Component.translatable("arcanearchives.text."+key,values);}
    /** Wording kept from the original language files, which already have translations. */
    public static MutableComponent original(String key,Object... values){return Component.translatable("arcanearchives."+key,values);}
    public static MutableComponent item(String name){return Component.translatable("item.arcanearchives."+name);}
}
