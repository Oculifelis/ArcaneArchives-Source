package com.aranaira.arcanearchives;

import net.minecraftforge.common.ForgeConfigSpec;

/** Legacy restart settings shared by the client and dedicated server. */
public final class ArchiveLegacyConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ARSENAL,RESONATOR_COMPLETE,RESONATOR_TICKING,BRAZIER_PICKUP;
    public static final ForgeConfigSpec.DoubleValue RESONATOR_VOLUME;
    static {
        var b=new ForgeConfigSpec.Builder();
        ARSENAL=b.comment("Keep gems registered, but hide them from creative/JEI and omit gem/socket recipes when false. Restart required.").worldRestart().define("enableArsenal",true);
        RESONATOR_COMPLETE=b.define("resonatorCompleteSound",true);
        RESONATOR_TICKING=b.define("resonatorTickingSound",true);
        RESONATOR_VOLUME=b.defineInRange("resonatorTickVolume",.15,0,1);
        BRAZIER_PICKUP=b.define("brazierPickupSound",true);
        SPEC=b.build();
    }
    public static boolean arsenal(){return ArchiveModules.ARSENAL&&(!SPEC.isLoaded()||ARSENAL.get());}
    public static boolean arsenalItem(net.minecraft.world.item.Item item){return item instanceof GemItem||item==AA.item("gemsocket");}
    public static void guideFlag(){if(!com.aranaira.arcanearchives.ArchiveModules.PATCHOULI)return;
        try {
            var api=Class.forName("vazkii.patchouli.api.PatchouliAPI").getMethod("get").invoke(null);
            Class.forName("vazkii.patchouli.api.PatchouliAPI$IPatchouliAPI").getMethod("setConfigFlag",String.class,boolean.class).invoke(api,"arcanearchives:arsenal_enabled",arsenal());
            for(String group:ArchiveModules.features())Class.forName("vazkii.patchouli.api.PatchouliAPI$IPatchouliAPI").getMethod("setConfigFlag",String.class,boolean.class).invoke(api,"arcanearchives:"+group,ArchiveModules.on(group));
        } catch(ClassNotFoundException absent) { /* Patchouli is optional. */ }
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Could not set Patchouli's Arsenal flag",failure);}
    }
}
