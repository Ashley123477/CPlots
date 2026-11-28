package com.ashley.cplots.team;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.tools.ToolProvider;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Runs the production registration and JSON persistence code without a Minecraft world. */
class RentRegistrationTest {
    @TempDir Path temporary;

    @Test void repeatedRegistrationPreservesDimensionsCountsAndUnchangedFiles() throws Exception {
        Path sources = temporary.resolve("sources"), classes = temporary.resolve("classes");
        Files.createDirectories(classes);
        Map<String, String> stubs = new LinkedHashMap<>();
        stubs.put("net.minecraft.world.level.Level", "public class Level { private final String id; public Level(String id){this.id=id;} public Level dimension(){return this;} public String location(){return id;} }");
        stubs.put("net.minecraft.world.entity.player.Player", "public class Player { public java.util.UUID getUUID(){return java.util.UUID.randomUUID();} public Player getName(){return this;} public String getString(){return \"Player\";} }");
        stubs.put("net.minecraft.world.level.storage.LevelResource", "public class LevelResource { public static final LevelResource ROOT=new LevelResource(); }");
        stubs.put("net.minecraft.server.MinecraftServer", "public class MinecraftServer { private final java.nio.file.Path path; public MinecraftServer(java.nio.file.Path p){path=p;} public java.nio.file.Path getWorldPath(net.minecraft.world.level.storage.LevelResource r){return path;} }");
        stubs.put("com.ashley.cplots.main.CPlotsRef", "public class CPlotsRef { public static final String CONFIG_DIR=\"unused\"; }");
        stubs.put("com.ashley.cplots.main.CPlots", "public class CPlots { public static final Diagnostics LOGGER=new Diagnostics(); public static boolean isModLoaded(String id){return false;} public static class Diagnostics { public int changes; public void debug(String format,Object... values){changes++;} } }");
        stubs.put("com.ashley.cplots.api.util.helper.RegionTeamHelper", "public class RegionTeamHelper { public static boolean hasTeam(net.minecraft.world.entity.player.Player p){return false;} }");
        stubs.put("com.ashley.cplots.api.util.helper.TeamHelper", "public class TeamHelper { public static boolean isFTBTeamsLoaded(){return false;} }");
        stubs.put("com.ashley.cplots.persistence.PersistentPlots", "public class PersistentPlots { public static int expirations; public static void expire(){expirations++;} public static void synchronizeTenantNames(){} }");
        stubs.put("dev.ftb.mods.ftbteams.api.TeamRank", "public class TeamRank { public static final TeamRank OFFICER=new TeamRank(); public boolean isAtLeast(TeamRank rank){return false;} }");
        stubs.put("dev.ftb.mods.ftbteams.api.FTBTeamsAPI", "public class FTBTeamsAPI { public static FTBTeamsAPI api(){return new FTBTeamsAPI();} public FTBTeamsAPI getManager(){return this;} public java.util.Optional<FTBTeamsAPI> getTeamByID(java.util.UUID id){return java.util.Optional.empty();} public TeamRank getRankForPlayer(java.util.UUID id){return TeamRank.OFFICER;} }");
        stubs.put("com.ashley.cplots.team.RegionTeamPlayer", "public class RegionTeamPlayer { protected java.util.UUID id; protected String name; public RegionTeamPlayer(java.util.UUID id,String name){this.id=id;this.name=name;} public RegionTeamPlayer(net.minecraft.world.entity.player.Player p){this(p.getUUID(),\"Player\");} public java.util.UUID getID(){return id;} public String getName(){return name;} public void setName(String name){this.name=name;} }");
        stubs.put("com.ashley.cplots.team.RegionTeamMember", "public class RegionTeamMember extends RegionTeamPlayer { private boolean owner; public RegionTeamMember(java.util.UUID id){super(id,\"Player\");} public RegionTeamMember(net.minecraft.world.entity.player.Player p){super(p);} public boolean isOwner(){return owner;} public void setOwnerStatus(boolean value){owner=value;} }");
        stubs.put("com.ashley.cplots.api.Location", "public class Location { private final net.minecraft.world.level.Level level; private final int x,y,z; public Location(net.minecraft.world.level.Level level,int x,int y,int z){this.level=level;this.x=x;this.y=y;this.z=z;} public net.minecraft.world.level.Level getLevel(){return level;} public int getX(){return x;} public int getY(){return y;} public int getZ(){return z;} }");
        stubs.put("com.ashley.cplots.block.entity.RentAcceptorBlockEntity", "public class RentAcceptorBlockEntity { public String rentType; private final com.ashley.cplots.api.Location location; public RentAcceptorBlockEntity(net.minecraft.world.level.Level level,String type){location=new com.ashley.cplots.api.Location(level,10,64,20);rentType=type;} public com.ashley.cplots.api.Location getLocation(){return location;} public net.minecraft.world.level.Level getLevel(){return location.getLevel();} public Object getBlockPos(){return \"10,64,20\";} }");
        String gsonPath = Path.of(com.google.gson.Gson.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        List<String> arguments = new ArrayList<>(List.of("-proc:none", "-d", classes.toString(), "-classpath", gsonPath));
        for (var stub : stubs.entrySet()) {
            Path file = sources.resolve(stub.getKey().replace('.', '/') + ".java");
            Files.createDirectories(file.getParent());
            Files.writeString(file, "package " + stub.getKey().substring(0, stub.getKey().lastIndexOf('.')) + "; " + stub.getValue());
            arguments.add(file.toString());
        }
        for (String source : List.of("team/RegionTeam", "file/RegionTeamsFile", "api/util/helper/FileHelper", "api/util/helper/AtomicJsonFile"))
            arguments.add(Path.of("src/main/java/com/ashley/cplots/" + source + ".java").toString());
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(String[]::new)));
        // Only Gson is shared with the host; all Minecraft and mod classes use the isolated harness.
        ClassLoader gsonOnly = new ClassLoader(ClassLoader.getPlatformClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("com.google.gson.")) return Class.forName(name);
                return super.loadClass(name, resolve);
            }
        };
        try (var loader = new URLClassLoader(new java.net.URL[]{classes.toUri().toURL()}, gsonOnly)) {
            var serverClass = loader.loadClass("net.minecraft.server.MinecraftServer");
            var fileHelper = loader.loadClass("com.ashley.cplots.api.util.helper.FileHelper");
            fileHelper.getMethod("configure", serverClass).invoke(null, serverClass.getConstructor(Path.class).newInstance(temporary));
            var teamClass = loader.loadClass("com.ashley.cplots.team.RegionTeam");
            var teamsClass = loader.loadClass("com.ashley.cplots.file.RegionTeamsFile");
            Object team = teamClass.getMethod("create", String.class, loader.loadClass("net.minecraft.world.entity.player.Player"), UUID.class).invoke(null, "registration", null, null);
            var levelClass = loader.loadClass("net.minecraft.world.level.Level");
            var rentClass = loader.loadClass("com.ashley.cplots.block.entity.RentAcceptorBlockEntity");
            var register = teamClass.getMethod("addRentAcceptorPosition", rentClass);
            var positions = teamClass.getMethod("getOwnedRentAcceptorPositions");
            var count = teamClass.getMethod("getRentAcceptorCountOfType", levelClass, String.class);
            Object overworld = levelClass.getConstructor(String.class).newInstance("minecraft:overworld");
            Object nether = levelClass.getConstructor(String.class).newInstance("minecraft:the_nether");
            Object rent = rentClass.getConstructor(levelClass, String.class).newInstance(overworld, "Residential");
            Path json = temporary.resolve("data/cplots/RegionTeams.json");
            register.invoke(team, rent);
            assertEquals(1, ((List<?>) positions.invoke(team)).size());
            assertEquals(1, count.invoke(team, overworld, "residential"));
            assertUnchanged(json, () -> { for (int i=0;i<1200;i++) register.invoke(team, rent); });
            rentClass.getField("rentType").set(rent, "RESIDENTIAL");
            assertUnchanged(json, () -> register.invoke(team, rent));
            Object other = rentClass.getConstructor(levelClass, String.class).newInstance(nether, "Residential");
            register.invoke(team, other);
            assertEquals(2, ((List<?>) positions.invoke(team)).size());
            assertEquals(2, count.invoke(team, overworld, "Residential"));
            rentClass.getField("rentType").set(rent, "Commercial");
            register.invoke(team, rent);
            assertEquals(2, ((List<?>) positions.invoke(team)).size());
            assertEquals(1, count.invoke(team, overworld, "Residential"));
            assertEquals(1, count.invoke(team, overworld, "Commercial"));
            teamsClass.getMethod("init").invoke(null);
            Object restored = ((List<?>) teamsClass.getField("teams").get(null)).getFirst();
            assertEquals(2, ((List<?>) positions.invoke(restored)).size());
            assertEquals(1, count.invoke(restored, overworld, "Commercial"));
            assertUnchanged(json, () -> { for (int i=0;i<1200;i++) { register.invoke(restored, rent); register.invoke(restored, other); } });
            Object logger = loader.loadClass("com.ashley.cplots.main.CPlots").getField("LOGGER").get(null);
            assertEquals(3, logger.getClass().getField("changes").get(logger), "Only two additions and one type change should log");
            Object collision = teamClass.getMethod("create", String.class, loader.loadClass("net.minecraft.world.entity.player.Player"), UUID.class).invoke(null, "collision", null, null);
            var rename = teamClass.getMethod("tryRename", String.class);
            assertEquals(false, rename.invoke(restored, "COLLISION"));
            assertEquals(true, rename.invoke(restored, "REGISTRATION"));
            assertEquals(false, rename.invoke(restored, " "));
            teamClass.getMethod("delete").invoke(collision);
            var members = (List<Object>)teamClass.getMethod("getMembers").invoke(restored);
            var memberType = loader.loadClass("com.ashley.cplots.team.RegionTeamMember");
            UUID ownerId = UUID.randomUUID(), remainingId = UUID.randomUUID();
            members.add(memberType.getConstructor(UUID.class).newInstance(ownerId));
            members.add(memberType.getConstructor(UUID.class).newInstance(remainingId));
            var remove = teamClass.getMethod("removeMember", UUID.class);
            remove.invoke(restored, ownerId);
            assertEquals(remainingId, teamClass.getMethod("getOwnerUUID").invoke(restored));
            assertEquals(1, ((List<?>)teamsClass.getField("teams").get(null)).size());
            remove.invoke(restored, remainingId);
            assertTrue(((List<?>)teamsClass.getField("teams").get(null)).isEmpty());
            assertEquals(2, loader.loadClass("com.ashley.cplots.persistence.PersistentPlots").getField("expirations").get(null));
            teamsClass.getMethod("init").invoke(null);
            assertTrue(((List<?>)teamsClass.getField("teams").get(null)).isEmpty(), "Empty local team returned after restart");
        }
    }
    private void assertUnchanged(Path file, CheckedAction action) throws Exception {
        byte[] contents = Files.readAllBytes(file);
        var sentinel = java.nio.file.attribute.FileTime.fromMillis(1_000_000);
        Files.setLastModifiedTime(file, sentinel);
        action.run();
        assertArrayEquals(contents, Files.readAllBytes(file));
        assertEquals(sentinel, Files.getLastModifiedTime(file), "Unchanged registration rewrote the JSON file");
    }
    @FunctionalInterface interface CheckedAction { void run() throws Exception; }
}
