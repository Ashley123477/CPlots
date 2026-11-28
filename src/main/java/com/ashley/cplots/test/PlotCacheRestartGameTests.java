package com.ashley.cplots.test;

import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.PlotsFile;
import com.ashley.cplots.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;

@GameTestHolder("cplots_sheets_restart")
@PrefixGameTestTemplate(false)
public final class PlotCacheRestartGameTests {
    @GameTest(templateNamespace="cplots_sheets_restart", template="test_empty", timeoutTicks=200)
    public static void offlineStartupRecoversCacheAndOccupiedNbt(GameTestHelper helper) throws Exception {
        helper.assertValueEqual(PlotsFile.list.get("bilbo_motel_room").getRentTimeHours(), .5f, "Startup did not use the last-valid cache instead of local definitions");
        var rent = new RentAcceptorBlockEntity(helper.absolutePos(new BlockPos(1, 1, 1)), BlockRegistry.RENT_ACCEPTOR.get().defaultBlockState());
        try (var input = new java.io.DataInputStream(Files.newInputStream(Path.of("occupied-sheet-test.nbt")))) {
            rent.loadWithComponents(net.minecraft.nbt.NbtIo.read(input), helper.getLevel().registryAccess());
        }
        rent.setLevel(helper.getLevel());
        rent.injectValuesFromFile();
        helper.assertValueEqual(rent.fileKey, "bilbo_motel_room", "Restart lost FileKey");
        helper.assertValueEqual(rent.maxRentHours, 8f, "Restart changed occupied rental duration");
        helper.assertTrue(rent.getResidentTeam() != null, "Restart lost world-scoped team link");
        helper.assertTrue(rent.getRemainingRentSeconds() > 28000, "Restart lost the occupied rental period");
        long revision = PlotsFile.revision;
        Path cache = Path.of("config/cplots/Plots.last-valid.json");
        byte[] saved = Files.readAllBytes(cache);
        helper.runAfterDelay(40, () -> {
            try {
                helper.assertValueEqual(PlotsFile.revision, revision, "Failed offline startup published new definitions");
                helper.assertTrue(java.util.Arrays.equals(saved, Files.readAllBytes(cache)), "Offline startup modified valid cache");
                helper.succeed();
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
    }
}
