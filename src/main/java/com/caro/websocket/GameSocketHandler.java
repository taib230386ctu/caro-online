
package com.caro.websocket;

import com.caro.model.GameState;
import com.caro.service.RoomService;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class GameSocketHandler extends TextWebSocketHandler {

    private static final long GRACE_MS = 30_000;

    private final RoomService roomService;

    private final Map<String, Match> matches =
            new ConcurrentHashMap<>();

    private final Map<String, String> sessionRooms =
            new ConcurrentHashMap<>();

    private final Map<String, Character> sessionRoles =
            new ConcurrentHashMap<>();

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "caro-game-clock");
                thread.setDaemon(true);
                return thread;
            });

    // Du lieu cua mot tran dau
    private static class Match {
        GameState game = new GameState();

        WebSocketSession xSession;
        WebSocketSession oSession;

        Long xDisconnectedAt;
        Long oDisconnectedAt;

        boolean xRematch = false;
        boolean oRematch = false;
    }

    public GameSocketHandler(RoomService roomService) {
        this.roomService = roomService;

        // Server cap nhat dong ho moi giay
        scheduler.scheduleAtFixedRate(
                this::updateAllMatches,
                1, 1, TimeUnit.SECONDS
        );
    }

    // Ket noi vao tran dau
    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        try {
            Map<String, String> params = readQuery(
                    session.getUri() == null
                            ? null
                            : session.getUri().getRawQuery()
            );

            String code = params.getOrDefault("code", "")
                    .toUpperCase(java.util.Locale.ROOT);

            String playerId =
                    params.getOrDefault("playerId", "");

            char symbol =
                    roomService.getPlayerSymbol(code, playerId);

            Match match = matches.computeIfAbsent(
                    code, k -> new Match()
            );

            synchronized (match) {
                WebSocketSession old = symbol == 'X'
                        ? match.xSession : match.oSession;

                if (symbol == 'X') {
                    match.xSession = session;
                    match.xDisconnectedAt = null;
                } else {
                    match.oSession = session;
                    match.oDisconnectedAt = null;
                }

                sessionRooms.put(session.getId(), code);
                sessionRoles.put(session.getId(), symbol);

                send(session, "ROLE|" + symbol);

                // Gui ten hai nguoi choi
                Map<String, String> names =
                        roomService.getPlayerNames(code);

                String xName = encode(names.get("X"));
                String oName = encode(names.get("O"));

                broadcast(match,
                        "INFO|" + xName + "|" + oName);

                broadcastState(match);

                // Dong ket noi cu neu nguoi choi tai lai trang
                if (old != null && old != session && old.isOpen()) {
                    old.close();
                }
            }

        } catch (Exception e) {
            session.close(CloseStatus.POLICY_VIOLATION);
        }
    }

    // Nhan lenh tu trinh duyet
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) throws Exception {

        String code = sessionRooms.get(session.getId());
        Character role = sessionRoles.get(session.getId());

        if (code == null || role == null) return;

        Match match = matches.get(code);
        if (match == null) return;

        synchronized (match) {
            WebSocketSession active = role == 'X'
                    ? match.xSession : match.oSession;

            if (active != session) return;

            try {
                // Xac nhan van con quyen tham gia
                Map<String, String> params = readQuery(
                        session.getUri().getRawQuery()
                );

                String playerId =
                        params.getOrDefault("playerId", "");

                if (roomService.getPlayerSymbol(code, playerId)
                        != role) {
                    throw new IllegalStateException(
                            "Khong co quyen choi");
                }

                String payload = message.getPayload();

                if (payload.startsWith("MOVE:")) {
                    handleMove(match, role, payload);

                } else if (payload.equals("SURRENDER")) {
                    handleSurrender(match, role);

                } else if (payload.equals("REMATCH")) {
                    handleRematch(match, role);

                } else {
                    throw new IllegalArgumentException(
                            "Lenh khong hop le");
                }

            } catch (Exception e) {
                send(session, "ERROR|" + e.getMessage());
            }
        }
    }

    // Xu ly nuoc danh
    private void handleMove(
            Match match, char role, String payload) {

        if (!bothConnected(match)) {
            throw new IllegalStateException(
                    "Dang cho doi thu ket noi");
        }

        String[] parts = payload.split(":");

        if (parts.length != 3) {
            throw new IllegalArgumentException(
                    "Nuoc di khong hop le");
        }

        int row = Integer.parseInt(parts[1]);
        int col = Integer.parseInt(parts[2]);

        match.game.play(role, row, col);

        broadcastState(match);
    }

    // Dau hang
    private void handleSurrender(Match match, char role) {

        if (match.game.getWinner() != '-') return;

        char opponent = role == 'X' ? 'O' : 'X';

        match.game.finish(
                opponent,
                "Nguoi choi " + role + " dau hang"
        );

        broadcastState(match);
    }

    // Yeu cau tai dau
    private void handleRematch(Match match, char role) {

        if (match.game.getWinner() == '-') {
            throw new IllegalStateException(
                    "Tran dau chua ket thuc");
        }

        if (!bothConnected(match)) {
            throw new IllegalStateException(
                    "Can du 2 nguoi de tai dau");
        }

        if (role == 'X') {
            match.xRematch = true;
        } else {
            match.oRematch = true;
        }

        if (match.xRematch && match.oRematch) {
            // Tao ban co va dong ho moi
            match.game = new GameState();

            match.xRematch = false;
            match.oRematch = false;
        }

        broadcastState(match);
    }

    // Kiem tra hai nguoi co online khong
    private boolean bothConnected(Match match) {
        return isConnected(match.xSession)
                && isConnected(match.oSession);
    }

    private boolean isConnected(WebSocketSession session) {
        return session != null && session.isOpen();
    }

    // Cap nhat tat ca tran dau moi giay
    private void updateAllMatches() {
        try {
            long now = System.currentTimeMillis();

            for (Map.Entry<String, Match> entry :
                    matches.entrySet()) {

                String code = entry.getKey();
                Match match = entry.getValue();

                synchronized (match) {

                    if (matches.get(code) != match) continue;

                    // Don dep neu phong da bi xoa
                    if (!roomService.roomExists(code)) {
                        matches.remove(code, match);
                        continue;
                    }

                    boolean xOnline = isConnected(match.xSession);
                    boolean oOnline = isConnected(match.oSession);

                    // Khong ai online: don dep sau thoi gian cho
                    if (!xOnline && !oOnline) {
                        Long last = latestDisconnect(match);

                        if (last != null && now - last >= GRACE_MS) {
                            matches.remove(code, match);
                            roomService.deleteRoom(code);
                        }
                        continue;
                    }

                    if (match.game.getWinner() == '-') {

                        // Neu mot nguoi mat ket noi qua 30 giay
                        if (!xOnline
                                && match.xDisconnectedAt != null
                                && now - match.xDisconnectedAt
                                >= GRACE_MS) {

                            match.game.finish(
                                    'O', "X mat ket noi qua 30 giay");

                        } else if (!oOnline
                                && match.oDisconnectedAt != null
                                && now - match.oDisconnectedAt
                                >= GRACE_MS) {

                            match.game.finish(
                                    'X', "O mat ket noi qua 30 giay");

                        } else if (xOnline && oOnline) {
                            // Chi chay dong ho khi ca hai online
                            match.game.tick();
                        }
                    }

                    broadcastState(match);
                }
            }
        } catch (Exception e) {
            System.err.println(
                    "Loi cap nhat dong ho: " + e.getMessage()
            );
        }
    }

    private Long latestDisconnect(Match match) {
        if (match.xDisconnectedAt == null) {
            return match.oDisconnectedAt;
        }

        if (match.oDisconnectedAt == null) {
            return match.xDisconnectedAt;
        }

        return Math.max(
                match.xDisconnectedAt,
                match.oDisconnectedAt
        );
    }

    // Gui trang thai tran cho hai nguoi
    private void broadcastState(Match match) {

        Map<String, Object> data = match.game.snapshot();

        long now = System.currentTimeMillis();


        String state = "STATE|"
                + data.get("turn") + "|"
                + data.get("winner") + "|"
                + data.get("board") + "|"
                + data.get("turnSeconds") + "|"
                + encode(String.valueOf(data.get("reason"))) + "|"
                + isConnected(match.xSession) + "|"
                + isConnected(match.oSession) + "|"
                + match.xRematch + "|"
                + match.oRematch + "|"
                + remaining(match.xDisconnectedAt, now) + "|"
                + remaining(match.oDisconnectedAt, now);


        broadcast(match, state);
    }

    private int remaining(Long disconnectedAt, long now) {
        if (disconnectedAt == null) return -1;

        return (int) Math.max(
                0,
                (GRACE_MS - (now - disconnectedAt) + 999) / 1000
        );
    }

    // Gui thong diep cho hai nguoi
    private void broadcast(Match match, String text) {
        sendSafely(match.xSession, text);
        sendSafely(match.oSession, text);
    }

    private void sendSafely(
            WebSocketSession session, String message) {

        if (!isConnected(session)) return;

        try {
            send(session, message);
        } catch (Exception e) {
            System.err.println(
                    "Loi gui WebSocket: " + e.getMessage()
            );
        }
    }

    private void send(
            WebSocketSession session, String message)
            throws Exception {

        synchronized (session) {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(message));
            }
        }
    }

    // Khi nguoi choi mat ket noi
    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        String code = sessionRooms.remove(session.getId());
        Character role = sessionRoles.remove(session.getId());

        if (code == null || role == null) return;

        Match match = matches.get(code);
        if (match == null) return;

        synchronized (match) {
            long now = System.currentTimeMillis();

            if (role == 'X' && match.xSession == session) {
                match.xSession = null;
                match.xDisconnectedAt = now;

            } else if (role == 'O' && match.oSession == session) {
                match.oSession = null;
                match.oDisconnectedAt = now;
            }

            broadcastState(match);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(
                value == null ? "" : value,
                StandardCharsets.UTF_8
        ).replace("+", "%20");
    }

    private Map<String, String> readQuery(String query) {
        Map<String, String> result = new ConcurrentHashMap<>();

        if (query == null || query.isBlank()) {
            return result;
        }

        for (String entry : query.split("&")) {
            String[] pair = entry.split("=", 2);

            if (pair.length == 2) {
                result.put(
                        URLDecoder.decode(
                                pair[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(
                                pair[1], StandardCharsets.UTF_8)
                );
            }
        }

        return result;
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }
}
