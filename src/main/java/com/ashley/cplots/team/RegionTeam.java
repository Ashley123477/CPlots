package com.ashley.cplots.team;

import com.ashley.cplots.api.util.helper.RegionTeamHelper;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.file.RegionTeamsFile;
import com.ashley.cplots.main.CPlots;
import com.calemi.ccore.api.general.Location;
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
            System.out.println("[DEBUG] Team with ID " + idToUse + " already exists. Skipping creation.");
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
        System.out.println("[DEBUG] Added new RegionTeam: " + name + " with ID " + team.getId());
        RegionTeamsFile.save();

        return team;
    }

    public void delete() {
        RegionTeamsFile.teams.remove(this);
        RegionTeamsFile.save();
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

        members.remove(memberToRemove);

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

    public void changeOwner(Player newOwner) {
        // Find the current owner in the team
        RegionTeamMember currentOwner = members.stream()
                .filter(member -> member.isOwner())
                .findFirst()
                .orElse(null);

        if (currentOwner != null) {
            currentOwner.setOwnerStatus(false); // Remove the owner status from the current owner
        }

        // Find the new owner in the team and set them as the owner
        RegionTeamMember newOwnerMember = members.stream()
                .filter(member -> member.getID().equals(newOwner.getUUID()))
                .findFirst()
                .orElse(null);

        if (newOwnerMember != null) {
            newOwnerMember.setOwnerStatus(true); // Set the new player as the owner
        }

        // Save the updated team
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
        this.name = name;
        RegionTeamsFile.save();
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
        System.out.println("[DEBUG] Adding Rent Acceptor Position: " + rentAcceptor.getLocation() + " with type: " + rentAcceptor.rentType);

        for (RentAcceptorPos pos : getOwnedRentAcceptorPositions()) {

            if (pos.x == rentAcceptor.getLocation().getX() && pos.y == rentAcceptor.getLocation().getY() && pos.z == rentAcceptor.getLocation().getZ()) {

                if (!pos.type.equalsIgnoreCase(rentAcceptor.rentType)) {
                    System.out.println("[DEBUG] Updating RentAcceptorPos type to: " + rentAcceptor.rentType);
                    pos.setType(rentAcceptor.rentType);
                    RegionTeamsFile.save();
                }

                return;
            }
        }

        getOwnedRentAcceptorPositions().add(RentAcceptorPos.fromLocation(rentAcceptor.rentType, rentAcceptor.getLocation()));
        System.out.println("[DEBUG] New RentAcceptorPos added with type: " + rentAcceptor.rentType);
        RegionTeamsFile.save();
    }

    public void removeRentAcceptorPosition(Location location) {

        for (RentAcceptorPos pos : getOwnedRentAcceptorPositions()) {

            if (pos.x == location.getX() && pos.y == location.getY() && pos.z == location.getZ()) {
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
            return new RentAcceptorPos(type, location.getX(), location.getY(), location.getZ());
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