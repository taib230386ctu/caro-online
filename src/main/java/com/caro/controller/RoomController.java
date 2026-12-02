
package com.caro.controller;

import com.caro.service.RoomService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    public record PlayerRequest(
            String playerId,
            String playerName) {}

    public record ReadyRequest(
            String playerId,
            boolean ready) {}

    public record LeaveRequest(String playerId) {}

    @PostMapping
    public Map<String, Object> create(
            @RequestBody PlayerRequest request) {

        return roomService.createRoom(
                request.playerId(),
                request.playerName());
    }

    @PostMapping("/{code}/join")
    public Map<String, Object> join(
            @PathVariable String code,
            @RequestBody PlayerRequest request) {

        return roomService.joinRoom(
                code,
                request.playerId(),
                request.playerName());
    }

    @GetMapping("/{code}")
    public Map<String, Object> getRoom(
            @PathVariable String code,
            @RequestParam String playerId) {

        return roomService.getRoom(code, playerId);
    }

    @PostMapping("/{code}/ready")
    public Map<String, Object> ready(
            @PathVariable String code,
            @RequestBody ReadyRequest request) {

        return roomService.setReady(
                code,
                request.playerId(),
                request.ready());
    }

    @PostMapping("/{code}/leave")
    public Map<String, String> leave(
            @PathVariable String code,
            @RequestBody LeaveRequest request) {

        roomService.leaveRoom(code, request.playerId());

        return Map.of("message", "Da roi phong");
    }
}
