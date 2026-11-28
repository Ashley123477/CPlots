package com.ashley.cplots.test;

import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.*;
import com.ashley.cplots.file.*;
import com.ashley.cplots.main.CPlotsRef;
import com.ashley.cplots.registry.BlockRegistry;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;
import java.nio.file.*;
import java.util.*;

@GameTestHolder("cplots_sheets")
@PrefixGameTestTemplate(false)
public final class PlotLoadingGameTests {
    @GameTest(templateNamespace="cplots_sheets", template="test_empty", timeoutTicks=400)
    public static void consoleReloadPreservesOccupiedPlotAndDeletedKey(GameTestHelper helper) throws Exception {
        var server = helper.getLevel().getServer();
        Path local = Path.of(CPlotsRef.CONFIG_DIR).resolve("Plots.json");
        String original = Files.readString(local);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BlockRegistry.REGION_PROTECTOR.get());
        helper.setBlock(pos.above(), BlockRegistry.RENT_ACCEPTOR.get());
        var protector = (RegionProtectorBlockEntity) helper.getBlockEntity(pos);
        var rent = (RentAcceptorBlockEntity) helper.getBlockEntity(pos.above());
        protector.profile.setOffset(new Location(helper.getLevel(), 1, 0, 0));
        protector.profile.setSize(new Location(helper.getLevel(), 2, 2, 2));
        protector.profile.setType(com.ashley.cplots.api.util.RegionProfile.Type.RESIDENTIAL);
        protector.checkForRentAcceptors();
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.CHEST);
        var chest = (ChestBlockEntity) helper.getBlockEntity(new BlockPos(2, 1, 1));
        chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
        helper.assertTrue(protector.savePlot(), "Could not create test reset template");
        var templates = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("generated/cplots/structures/plots");
        Map<Path, byte[]> snapshots = new HashMap<>();
        try (var paths = Files.walk(templates)) { for (Path path : paths.filter(Files::isRegularFile).toList()) snapshots.put(path, Files.readAllBytes(path)); }
        var team = RegionTeam.create("sheet_reload_test", helper.makeMockPlayer(GameType.SURVIVAL), null);
        rent.fileKey = "bilbo_motel_room"; rent.injectValuesFromFile();
        rent.maxRentHours = 8; // Explicit occupied fixture terms, independent of previous local reload attempts.
        rent.refillRentTime(); rent.setResidentTeam(team);
        rent.regionRuleSetOverride.ruleSets[0] = RegionRuleSet.RuleOverrideType.PREVENT;
        rent.markUpdated(); // Commit the fixture override to the authoritative ledger before async reload.
        var before = rent.saveWithoutMetadata(helper.getLevel().registryAccess());
        var geometry = protector.saveWithoutMetadata(helper.getLevel().registryAccess());
        var teams = RegionTeamsFile.teams;
        var players = PlayerDataFile.playerDataList;
        long revision = PlotsFile.revision;
        Files.writeString(local, "{\"bilbo_motel_room\":{\"rentType\":\"Commercial\",\"rentTimeHours\":0.5,\"rentCost\":999,\"autoReset\":true,\"resetTimeSeconds\":0}}");
        server.getCommands().getDispatcher().execute("cplots plots reload", server.createCommandSourceStack());
        helper.succeedWhen(() -> {
            helper.assertTrue(PlotsFile.revision > revision, "Async reload has not completed");
            try {
                rent.injectValuesFromFile();
                helper.assertValueEqual(PlotsFile.list.get("bilbo_motel_room").getRentTimeHours(), .5f, "Fractional duration was truncated");
                assertState(helper, rent, protector, chest, before, geometry, team, teams, players, snapshots);
                PlotsFile.list = Map.of(); rent.injectValuesFromFile();
                assertState(helper, rent, protector, chest, before, geometry, team, teams, players, snapshots);
                var loaded = new RentAcceptorBlockEntity(rent.getBlockPos(), rent.getBlockState());
                loaded.loadWithComponents(rent.saveWithoutMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
                helper.assertValueEqual(loaded.fileKey, "bilbo_motel_room", "FileKey did not survive NBT persistence");
                helper.assertValueEqual(loaded.residentTeamID, team.getId(), "Resident did not survive NBT persistence");
                helper.assertTrue(Math.abs(loaded.getRemainingRentSeconds() - rent.getRemainingRentSeconds()) <= 2, "Reload restarted active rental period");
                try (var output = new java.io.DataOutputStream(Files.newOutputStream(Path.of("occupied-sheet-test.nbt")))) {
                    net.minecraft.nbt.NbtIo.write(rent.saveWithoutMetadata(helper.getLevel().registryAccess()), output);
                }
                rent.residentTeamID = null;
                helper.assertTrue(com.ashley.cplots.api.util.helper.RentPayments.pay(helper.makeMockPlayer(GameType.SURVIVAL), rent).contains("retired"), "Deleted key allowed a new rental");
                rent.residentTeamID = team.getId();
                Files.writeString(local, original);
            } catch (java.io.IOException e) { throw new RuntimeException(e); }
        });
    }
    private static void assertState(GameTestHelper helper, RentAcceptorBlockEntity rent, RegionProtectorBlockEntity protector,
                                   ChestBlockEntity chest, net.minecraft.nbt.CompoundTag before, net.minecraft.nbt.CompoundTag geometry,
                                   RegionTeam team, Object teams, Object players, Map<Path, byte[]> snapshots) throws java.io.IOException {
        var after = rent.saveWithoutMetadata(helper.getLevel().registryAccess());
        for (String key : List.of("ResidentTeam", "ResidentTeamName", "RentType", "MaxRentTime", "LastRentRefreshTime", "CostToFillRentTime", "AutoPlotReset", "PlotResetTime", "IsPlotReset", "FileKey", "RegionRuleSet", "SecurityProfile"))
            helper.assertValueEqual(after.get(key), before.get(key), "Occupied state changed: " + key);
        helper.assertValueEqual(protector.saveWithoutMetadata(helper.getLevel().registryAccess()), geometry, "Protector geometry or rules changed");
        helper.assertTrue(rent.getResidentTeam() == team, "Team link changed");
        helper.assertTrue(RegionTeamsFile.teams == teams && PlayerDataFile.playerDataList == players, "Sheet reload refreshed world ownership files");
        helper.assertValueEqual(chest.getItem(0).getCount(), 7, "Plot inventory changed");
        for (var snapshot : snapshots.entrySet()) helper.assertTrue(Arrays.equals(snapshot.getValue(), Files.readAllBytes(snapshot.getKey())), "Reset template changed");
    }
}




