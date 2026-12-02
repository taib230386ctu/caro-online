
package com.caro.model;

public class Room {

    private final String code;

    private final String hostId;
    private final String hostName;

    private String guestId;
    private String guestName;

    private boolean hostReady;
    private boolean guestReady;

    public Room(String code, String hostId, String hostName) {
        this.code = code;
        this.hostId = hostId;
        this.hostName = hostName;
    }

    public String getCode() {
        return code;
    }

    public String getHostId() {
        return hostId;
    }

    public String getHostName() {
        return hostName;
    }

    public String getGuestId() {
        return guestId;
    }

    public String getGuestName() {
        return guestName;
    }

    public boolean isHostReady() {
        return hostReady;
    }

    public boolean isGuestReady() {
        return guestReady;
    }

    public boolean isFull() {
        return guestId != null;
    }

    public boolean isStarted() {
        return isFull() && hostReady && guestReady;
    }

    public boolean isMember(String playerId) {
        return hostId.equals(playerId)
                || (guestId != null && guestId.equals(playerId));
    }

    public void setGuest(String playerId, String name) {
        guestId = playerId;
        guestName = name;
        guestReady = false;
    }

    public void setReady(String playerId, boolean ready) {
        if (hostId.equals(playerId)) {
            hostReady = ready;
        } else if (playerId.equals(guestId)) {
            guestReady = ready;
        }
    }

    public void removeGuest() {
        guestId = null;
        guestName = null;
        guestReady = false;
        hostReady = false;
    }
}
