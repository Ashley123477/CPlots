package com.ashley.cplots.team;

import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.main.CPlots;
import com.ashley.cplots.api.Location;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RegionTeam {

    private UUID id;
    private String name;
    private final List<RegionTeamMember> members;
    private final List<RegionTeamPlayer> invited = new ArrayList<>();
    private final List<RegionTeamPlayer> allies = new ArrayList<>();
    private List<RentAcceptorPos> ownedRentAcceptorPositions = new ArrayList<>();

    private RegionTeam(String name, List<RegionTeamMember> members) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.members = members;
    }

    public static RegionTeam create(String name, Player admin, UUID ftbTeamID) {
        UUID idToUse = (CPlots.isModLoaded("ftbteams") && ftbTeamID != null) ? ftbTeamID : UUID.randomUUID();

        // Check if team already exists before creating a new one
        RegionTeam existingTeam = RegionTeamsFile.teams.stream()
                .filter(t -> t.getId().equals(idToUse))
                .findFirst()
                .orElse(null);

        if (existingTeam != null) {
            return existingTeam;
        }

        RegionTeam team = new RegionTeam(name, new ArrayList<>());
        team.id = idToUse;

        if (admin != null) {
            RegionTeamMember member = team.addMember(admin);
            if (member != null) {
                member.setOwnerStatus(true);
            }
        }

        RegionTeamsFile.teams.add(team);
        RegionTeamsFile.save();

        return team;
    }

    public void delete() {
        RegionTeamsFile.teams.remove(this);
        RegionTeamsFile.save();
        com.ashley.cplots.persistence.PersistentPlots.expire();
    }

    public RegionTeamMember addMember(Player player) {

        if (RegionTeamHelper.hasTeam(player)) {
            return null;
        }

        RegionTeamMember member = new RegionTeamMember(player);
        members.add(member);

        uninvite(player.getName().getString());
        disally(player.getName().getString());

        RegionTeamsFile.save();

        return member;
    }

    public void removeMember(UUID id) {

        RegionTeamMember memberToRemove = null;

        for (RegionTeamMember member : getMembers()) {

            if (member.getID().equals(id)) {
                memberToRemove = member;
                break;
            }
        }

        if (memberToRemove == null) return;
        members.remove(memberToRemove);
        if (members.isEmpty()) { delete(); return; }

        boolean foundOwner = false;

        for (RegionTeamMember member : getMembers()) {

            if (member.isOwner()) {
                foundOwner = true;
                break;
            }
        }

        if (!foundOwner && members.size() > 0) {
            members.get(0).setOwnerStatus(true);
        }

        RegionTeamsFile.save();
    }

    public void removeMember(Player player) {
        removeMember(player.getUUID());
    }

    public boolean isMember(Player player) {

        for (RegionTeamMember member : getMembers()) {

            if (member.getID().equals(player.getUUID())) {
                return true;
            }
        }

        return false;
    }

    public boolean isOwner(Player player) {

        for (RegionTeamMember member : getMembers()) {

            if (member.getID().equals(player.getUUID())) {

                if (member.isOwner()) {
                    return true;
                }
            }
        }

        return false;
    }

    public boolean isOfficer(Player player) {
        if (isOwner(player)) return true;
        if (com.ashley.cplots.api.util.helper.TeamHelper.isFTBTeamsLoaded()) {
            var manager=dev.ftb.mods.ftbteams.api.FTBTeamsAPI.api().getManager();
            var party=manager.getTeamByID(id).orElse(null);
            return party!=null && party.getRankForPlayer(player.getUUID()).isAtLeast(dev.ftb.mods.ftbteams.api.TeamRank.OFFICER);
        }
        return false;
    }

    public void changeOwner(Player newOwner) {
        changeOwner(newOwner.getUUID());
    }

    public void changeOwner(UUID newOwner) {
        if (members.stream().noneMatch(member -> member.getID().equals(newOwner))) return;
        members.forEach(member -> member.setOwnerStatus(member.getID().equals(newOwner)));
        RegionTeamsFile.save();
    }

    /** Reconcile authoritative party membership while preserving plot ownership and local invitations. */
    public void syncPartyMembers(java.util.Map<UUID, String> partyMembers, UUID owner) {
        members.removeIf(member -> !partyMembers.containsKey(member.getID()));
        partyMembers.forEach((id, playerName) -> {
            RegionTeamMember member = members.stream().filter(candidate -> candidate.getID().equals(id)).findFirst().orElse(null);
            if (member == null) { member = new RegionTeamMember(id); members.add(member); }
            if (playerName != null && !playerName.isBlank()) member.setName(playerName);
            member.setOwnerStatus(id.equals(owner));
        });
        invited.removeIf(player -> partyMembers.containsKey(player.getID()));
        allies.removeIf(player -> partyMembers.containsKey(player.getID()));
        RegionTeamsFile.save();
    }

    public void setAlly(UUID id, String playerName, boolean allied) {
        allies.removeIf(player -> player.getID().equals(id));
        if (allied && members.stream().noneMatch(member -> member.getID().equals(id))) {
            allies.add(new RegionTeamPlayer(id, playerName == null ? "Unknown Player" : playerName));
        }
        RegionTeamsFile.save();
    }

    public void invite(Player player) {
        getInvited().add(new RegionTeamPlayer(player));
        RegionTeamsFile.save();
    }

    public void uninvite(String playerName) {

        for (RegionTeamPlayer teamPlayer : getInvited()) {

            if (teamPlayer.getName().equals(playerName)) {
                getInvited().remove(teamPlayer);
                break;
            }
        }

        RegionTeamsFile.save();
    }

    public boolean isInvited(Player player) {

        for (RegionTeamPlayer teamPlayer : getInvited()) {

            if (teamPlayer.getID().equals(player.getUUID())) {
                return true;
            }
        }

        return false;
    }

    public void ally(Player player) {
        getAllies().add(new RegionTeamPlayer(player));
        RegionTeamsFile.save();
    }

    public void disally(String playerName) {

        for (RegionTeamPlayer teamPlayer : getAllies()) {

            if (teamPlayer.getName().equals(playerName)) {
                getAllies().remove(teamPlayer);
                break;
            }
        }

        RegionTeamsFile.save();
    }

    public boolean isAlly(Player player) {

        for (RegionTeamPlayer ally : getAllies()) {

            if (ally.getID().equals(player.getUUID())) {
                return true;
            }
        }

        return false;
    }

    public boolean isAlly(String playerName) {

        for (RegionTeamPlayer ally : getAllies()) {

            if (ally.getName().equals(playerName)) {
                return true;
            }
        }

        return false;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if(java.util.Objects.equals(this.name,name)) return;
        String previous=this.name;
        this.name = name;
        try { RegionTeamsFile.save(); }
        catch(RuntimeException failure) { this.name=previous; throw failure; }
        com.ashley.cplots.persistence.PersistentPlots.synchronizeTenantNames();
    }

    /** Local commands must keep names unambiguous; FTB synchronization retains its own naming policy. */
    public static boolean nameAvailable(String name, UUID except) {
        return RegionTeamsFile.teams.stream().noneMatch(team -> !team.getId().equals(except)
                && team.getName().equalsIgnoreCase(name));
    }

    public boolean tryRename(String name) {
        if (name == null || name.isBlank() || name.length() > 16 || !name.equals(name.trim()) || !nameAvailable(name, id)) return false;
        setName(name);
        return true;
    }

    public List<RegionTeamMember> getMembers() {
        return members;
    }

    public List<RegionTeamPlayer> getInvited() {
        return invited;
    }

    public List<RegionTeamPlayer> getAllies() {
        return allies;
    }

    public List<RentAcceptorPos> getOwnedRentAcceptorPositions() {

        if (ownedRentAcceptorPositions == null) {
            ownedRentAcceptorPositions = new ArrayList<>();
        }

        return ownedRentAcceptorPositions;
    }

    public void addRentAcceptorPosition(RentAcceptorBlockEntity rentAcceptor) {

        for (RentAcceptorPos pos : getOwnedRentAcceptorPositions()) {

            if (pos.matchesDimension(rentAcceptor.getLevel()) && pos.x == rentAcceptor.getLocation().getX() && pos.y == rentAcceptor.getLocation().getY() && pos.z == rentAcceptor.getLocation().getZ()) {

                if (!pos.type.equalsIgnoreCase(rentAcceptor.rentType)) {
                    pos.setType(rentAcceptor.rentType);
                    CPlots.LOGGER.debug("Updated rent acceptor at {} in {} to type {}", rentAcceptor.getBlockPos(), rentAcceptor.getLevel().dimension().location(), rentAcceptor.rentType);
                    RegionTeamsFile.save();
                }

                return;
            }
        }

        getOwnedRentAcceptorPositions().add(RentAcceptorPos.fromLocation(rentAcceptor.rentType, rentAcceptor.getLocation()));
        CPlots.LOGGER.debug("Added rent acceptor at {} in {} with type {}", rentAcceptor.getBlockPos(), rentAcceptor.getLevel().dimension().location(), rentAcceptor.rentType);
        RegionTeamsFile.save();
    }

    public void removeRentAcceptorPosition(Location location) {

        for (RentAcceptorPos pos : getOwnedRentAcceptorPositions()) {

            if (pos.matchesDimension(location.getLevel()) && pos.x == location.getX() && pos.y == location.getY() && pos.z == location.getZ()) {
                ownedRentAcceptorPositions.remove(pos);
                RegionTeamsFile.save();
                return;
            }
        }
    }

    public int getRentAcceptorCountOfType(Level level, String rentAcceptorType) {

        int count = 0;

        for (RentAcceptorPos pos : getOwnedRentAcceptorPositions()) {

            if (rentAcceptorType.equalsIgnoreCase(pos.type)) {
                count++;
            }
        }

        return count;
    }

    public static class RentAcceptorPos {

        private String type;
        private final int x;
        private final int y;
        private final int z;
        private String dimension = "minecraft:overworld";

        public boolean matchesDimension(Level level) {
            return level != null && level.dimension().location().toString().equals(dimension == null ? "minecraft:overworld" : dimension);
        }

        private RentAcceptorPos(String type, int x, int y, int z) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void setType(String type) {
            this.type = type;
        }

        public static RentAcceptorPos fromLocation(String type, Location location) {
            RentAcceptorPos pos = new RentAcceptorPos(type, location.getX(), location.getY(), location.getZ());
            pos.dimension = location.getLevel().dimension().location().toString();
            return pos;
        }

        public static RentAcceptorPos fromCoordinates(String type, String dimension, int x, int y, int z) {
            RentAcceptorPos pos = new RentAcceptorPos(type,x,y,z); pos.dimension=dimension; return pos;
        }

        public Location getLocation(Level level) {
            return new Location(level, x, y, z);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            RentAcceptorPos pos = (RentAcceptorPos) o;
            return type.equalsIgnoreCase(pos.type) && x == pos.x && y == pos.y && z == pos.z;
        }
    }

    public UUID getOwnerUUID() {
        return members.stream()
                .filter(RegionTeamMember::isOwner)
                .map(RegionTeamMember::getID)
                .findFirst()
                .orElse(null);
    }
}
