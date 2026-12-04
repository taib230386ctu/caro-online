
package com.caro.controller;

import com.caro.service.RoomService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    // Du lieu tu frontend
    public record ReadyRequest(boolean ready) {}

    // Xac thuc tai khoan Firebase
    private FirebaseToken verifyUser(String authorization) {

        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Ban chua dang nhap"
            );
        }

        String token = authorization.substring(7).trim();

        if (token.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Thieu Firebase ID Token"
            );
        }

        try {
            return FirebaseAuth.getInstance()
                    .verifyIdToken(token);

        } catch (FirebaseAuthException e) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Token khong hop le hoac het han"
            );
        }
    }

    // Lay ten nguoi choi tu Firebase
    private String getPlayerName(FirebaseToken user) {

        String name = user.getName();

        if (name != null && !name.isBlank()) {
            return name.trim();
        }

        // Neu chua co displayName
        String email = user.getEmail();

        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf("@"));
        }

        return "Nguoi choi";
    }

    // TAO PHONG
    @PostMapping
    public Map<String, Object> create(
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {

        FirebaseToken user = verifyUser(authorization);

        return roomService.createRoom(
                user.getUid(),
                getPlayerName(user)
        );
    }

    // THAM GIA PHONG
    @PostMapping("/{code}/join")
    public Map<String, Object> join(
            @PathVariable String code,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {

        FirebaseToken user = verifyUser(authorization);

        return roomService.joinRoom(
                code,
                user.getUid(),
                getPlayerName(user)
        );
    }

    // LAY THONG TIN PHONG
    @GetMapping("/{code}")
    public Map<String, Object> getRoom(
            @PathVariable String code,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {

        FirebaseToken user = verifyUser(authorization);

        return roomService.getRoom(
                code,
                user.getUid()
        );
    }

    // SAN SANG / HUY SAN SANG
    @PostMapping("/{code}/ready")
    public Map<String, Object> ready(
            @PathVariable String code,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization,
            @RequestBody ReadyRequest request
    ) {

        FirebaseToken user = verifyUser(authorization);

        return roomService.setReady(
                code,
                user.getUid(),
                request.ready()
        );
    }

    // ROI PHONG
    @PostMapping("/{code}/leave")
    public Map<String, String> leave(
            @PathVariable String code,
            @RequestHeader(
                    value = "Authorization",
                    required = false
            ) String authorization
    ) {

        FirebaseToken user = verifyUser(authorization);

        roomService.leaveRoom(
                code,
                user.getUid()
        );

        return Map.of(
                "message",
                "Da roi phong"
        );
    }
}
