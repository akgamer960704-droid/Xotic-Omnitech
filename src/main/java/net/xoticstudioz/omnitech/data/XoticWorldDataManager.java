package net.xoticstudioz.omnitech.data;

import net.minecraft.server.MinecraftServer;

public final class XoticWorldDataManager {
    private XoticWorldDataManager() {}

    public static void ensureInitialized(MinecraftServer server) {
        if (server == null || server.overworld() == null) return;
        XoticAccountsData.get(server);
        XoticEconomyData.get(server);
        XoticServerCatalogData.get(server);
        NaturalCropTrackerData.get(server.overworld());
        XoticDeliveryData.get(server);
        VillageAtmLockdownData.get(server);
    }
}
