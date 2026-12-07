package com.aranaira.arcanearchives;

/** Keep older Automagia releases and standalone Archives installations loadable. */
public final class WorkshopPresence {
    public static final boolean AVAILABLE = available();
    private static boolean available() {
        if (!net.neoforged.fml.ModList.get().isLoaded("automagia")) return false;
        try {
            Class.forName("com.automagy.archive.WorkshopRequisitions", false, WorkshopPresence.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }
}
