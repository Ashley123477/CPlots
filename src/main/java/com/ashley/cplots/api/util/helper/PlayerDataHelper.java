package com.ashley.cplots.api.util.helper;

import java.util.UUID;

public class PlayerDataHelper {
    private UUID uuid;
    private String name;

    public PlayerDataHelper(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
