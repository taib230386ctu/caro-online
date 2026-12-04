
package com.caro.service;

import com.caro.model.Room;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HashMap;
@Service
public class RoomService {

    private final Map<String, Room> rooms =
            new ConcurrentHashMap<>();

    private final SecureRandom random = new SecureRandom();

    // Tao phong
    public synchronized Map<String, Object> createRoom(
            String playerId, String playerName) {

        String code;

        do {
            code = "CARO" + (100000 + random.nextInt(900000));
        } while (rooms.containsKey(code));

        Room room = new Room(code, playerId, playerName);
        rooms.put(code, room);

        return toResponse(room);
    }

    // Tham gia phong
    public synchronized Map<String, Object> joinRoom(
            String code, String playerId, String playerName) {

        Room room = findRoom(code);

        if (room.isMember(playerId)) {
            return toResponse(room);
        }

        if (room.isFull()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Phong da du 2 nguoi");
        }

        room.setGuest(playerId, playerName);

        return toResponse(room);
    }

    // Lay thong tin phong
    public synchronized Map<String, Object> getRoom(
            String code, String playerId) {

        Room room = findRoom(code);
        requireMember(room, playerId);
        return toResponse(room);
    }

    // Thay doi trang thai san sang
    public synchronized Map<String, Object> setReady(
            String code, String playerId, boolean ready) {

        Room room = findRoom(code);
        requireMember(room, playerId);

        if (!room.isFull()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Can du 2 nguoi de san sang");
        }

        if (room.isStarted()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Tran dau da bat dau");
        }

        room.setReady(playerId, ready);

        return toResponse(room);
    }

    // Roi phong
    public synchronized void leaveRoom(
            String code, String playerId) {

        Room room = findRoom(code);
        requireMember(room, playerId);

        if (room.getHostId().equals(playerId)) {
            rooms.remove(code);
        } else {
            room.removeGuest();
        }
    }

    private Room findRoom(String code) {
        Room room = rooms.get(code.toUpperCase());

        if (room == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Khong tim thay phong");
        }

        return room;
    }

    private void requireMember(Room room, String playerId) {
        if (!room.isMember(playerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Ban khong thuoc phong nay");
        }
    }

    private Map<String, Object> toResponse(Room room) {
        Map<String, Object> data = new LinkedHashMap<>();

        data.put("code", room.getCode());
        data.put("hostName", room.getHostName());
        data.put("guestName", room.getGuestName());
        data.put("hostReady", room.isHostReady());
        data.put("guestReady", room.isGuestReady());
        data.put("full", room.isFull());
        data.put("started", room.isStarted());

        data.put("status", room.isStarted() ? "READY"
                : room.isFull() ? "FULL" : "WAITING");

        return data;
    }

    // Lay vai tro X hoac O cua nguoi choi
    public synchronized char getPlayerSymbol(
            String code, String playerId) {

        Room room = findRoom(code);
        requireMember(room, playerId);

        if (!room.isStarted()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Phong chua san sang"
            );
        }

        if (room.getHostId().equals(playerId)) {
            return 'X';
        }

        return 'O';
    }

    // Lay ten hai nguoi choi trong phong
    public synchronized Map<String, String> getPlayerNames(
            String code) {

        Room room = findRoom(code);

        Map<String, String> names = new HashMap<>();

        names.put("X", room.getHostName());
        names.put("O", room.getGuestName() == null
                ? "Dang cho..." : room.getGuestName());

        return names;
    }

    // Xoa phong khi tran dau ket thuc
    public synchronized void deleteRoom(String code) {
        rooms.remove(code.toUpperCase(java.util.Locale.ROOT));
    }

    // Kiem tra phong co ton tai khong
    public synchronized boolean roomExists(String code) {
        return rooms.containsKey(
                code.toUpperCase(java.util.Locale.ROOT));
    }

    public synchronized Map<String, String> getPlayerIds(
            String code) {

        Room room = findRoom(code);

        if (!room.isFull()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Phong chua du hai nguoi"
            );
        }

        Map<String, String> ids = new HashMap<>();

        ids.put("X", room.getHostId());
        ids.put("O", room.getGuestId());

        return ids;
    }

}
