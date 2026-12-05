
package com.caro.websocket;

import com.google.api.core.ApiFuture;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

import com.caro.service.MatchHistoryService;
import com.google.api.core.ApiFutureCallback;
import com.google.api.core.ApiFutures;
import com.google.common.util.concurrent.MoreExecutors;
import java.util.UUID;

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
    private final MatchHistoryService matchHistoryService;
    // Ket noi WebSocket dang cho xac thuc Firebase
    private final Map<String, WebSocketSession> pendingAuth =
            new ConcurrentHashMap<>();

    // UID da duoc server xac minh cho tung WebSocket
    private final Map<String, String> sessionUsers =
            new ConcurrentHashMap<>();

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

        // Ma rieng cho tung van dau
        String matchId = UUID.randomUUID().toString();
        String roomCode;

        // Trang thai luu Firebase
        boolean historySaved = false;
        boolean historySaving = false;

        // Thoi diem duoc thu ghi tiep neu that bai
        long nextSaveAttemptAt = 0;

    }

    public GameSocketHandler(
            RoomService roomService,
            MatchHistoryService matchHistoryService) {

        this.roomService = roomService;
        this.matchHistoryService = matchHistoryService;

        scheduler.scheduleAtFixedRate(
                this::updateAllMatches,
                1, 1, TimeUnit.SECONDS
        );
    }

    // Ket noi vao tran dau

    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        // Chua cho vao tran neu chua xac thuc
        pendingAuth.put(session.getId(), session);

        // Yeu cau xac thuc trong vong 10 giay
        scheduler.schedule(() -> {
            if (pendingAuth.remove(session.getId(), session)) {
                try {
                    session.close(CloseStatus.POLICY_VIOLATION);
                } catch (Exception ignored) {
                }
            }
        }, 10, TimeUnit.SECONDS);
    }

    private void authenticateSession(
            WebSocketSession session,
            String payload) throws Exception {

        if (!payload.startsWith("AUTH|")) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        String idToken = payload.substring(5).trim();

        if (idToken.isEmpty() || idToken.length() > 8192) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        // Xac minh Firebase ID Token
        FirebaseToken decoded;

        try {
            decoded = FirebaseAuth.getInstance()
                    .verifyIdToken(idToken);
        } catch (Exception e) {
            pendingAuth.remove(session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        // UID nay lay tu token da xac minh
        String playerId = decoded.getUid();

        Map<String, String> params = readQuery(
                session.getUri() == null
                        ? null
                        : session.getUri().getRawQuery()
        );

        String code = params.getOrDefault("code", "")
                .toUpperCase(java.util.Locale.ROOT);

        if (code.isBlank()) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        // Server kiem tra nguoi nay co thuoc phong
        char symbol;

        try {
            symbol = roomService.getPlayerSymbol(
                    code, playerId
            );
        } catch (Exception e) {
            pendingAuth.remove(session.getId());
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        Match match = matches.computeIfAbsent(
                code, key -> new Match()
        );
        match.roomCode = code;

        synchronized (match) {
            if (!session.isOpen() ||
                    pendingAuth.get(session.getId()) != session) {
                return;
            }

            WebSocketSession old = symbol == 'X'
                    ? match.xSession
                    : match.oSession;

            if (symbol == 'X') {
                match.xSession = session;
                match.xDisconnectedAt = null;
            } else {
                match.oSession = session;
                match.oDisconnectedAt = null;
            }

            sessionRooms.put(session.getId(), code);
            sessionRoles.put(session.getId(), symbol);
            sessionUsers.put(session.getId(), playerId);

            pendingAuth.remove(session.getId());

            send(session, "ROLE|" + symbol);

            Map<String, String> names =
                    roomService.getPlayerNames(code);

            String xName = encode(names.get("X"));
            String oName = encode(names.get("O"));

            broadcast(
                    match,
                    "INFO|" + xName + "|" + oName
            );

            broadcastState(match);

            // Khi reconnect, dong ket noi cu
            if (old != null &&
                    old != session &&
                    old.isOpen()) {
                old.close();
            }
        }
    }



    // Nhan lenh tu trinh duyet

    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) throws Exception {

        String sessionId = session.getId();
        String payload = message.getPayload();

        String code = sessionRooms.get(sessionId);
        Character role = sessionRoles.get(sessionId);

        // Ket noi moi phai gui AUTH truoc
        if (code == null || role == null) {
            if (pendingAuth.containsKey(sessionId)) {
                authenticateSession(session, payload);
            } else {
                session.close(CloseStatus.POLICY_VIOLATION);
            }
            return;
        }

        // Khong chap nhan AUTH lai giua tran
        if (payload.startsWith("AUTH|")) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        Match match = matches.get(code);
        if (match == null) return;

        synchronized (match) {
            WebSocketSession active = role == 'X'
                    ? match.xSession
                    : match.oSession;

            if (active != session) return;

            try {
                // Lay UID da duoc Firebase xac minh
                String playerId = sessionUsers.get(sessionId);

                if (playerId == null ||
                        roomService.getPlayerSymbol(
                                code, playerId) != role) {

                    throw new IllegalStateException(
                            "Khong co quyen choi"
                    );
                }

                if (payload.startsWith("MOVE:")) {
                    handleMove(match, role, payload);

                } else if (payload.equals("SURRENDER")) {
                    handleSurrender(match, role);

                } else if (payload.equals("REMATCH")) {
                    handleRematch(match, role);

                } else if (payload.startsWith("CHAT|")) {
                    handleChat(match, role, payload);

                } else {
                    throw new IllegalArgumentException(
                            "Lenh khong hop le"
                    );
                }

            } catch (Exception e) {
                send(session, "ERROR|" + encode(
                        e.getMessage() == null
                                ? "Lenh khong hop le"
                                : e.getMessage()
                ));
            }
        }
    }

    // Gui tin nhan trong phong dau
    private void handleChat(Match match, char role, String payload) {
        if (!bothConnected(match)) {
            throw new IllegalStateException(
                    "Dang cho doi thu ket noi");
        }

        String text = payload.substring("CHAT|".length()).trim();

        if (text.isEmpty()) {
            throw new IllegalArgumentException(
                    "Tin nhan khong duoc de trong");
        }

        if (text.length() > 500) {
            throw new IllegalArgumentException(
                    "Tin nhan khong duoc dai hon 500 ky tu");
        }

        Map<String, String> names =
                roomService.getPlayerNames(match.roomCode);
        String name = names.get(String.valueOf(role));

        broadcast(
                match,
                "CHAT|" + role + "|"
                        + encode(name) + "|"
                        + encode(text)
        );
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
        if (!match.historySaved) {
            throw new IllegalStateException(
                    "Dang luu ket qua, vui long thu lai"
            );
        }
        if (role == 'X') {
            match.xRematch = true;
        } else {
            match.oRematch = true;
        }


        if (match.xRematch && match.oRematch) {

            char startingSymbol =
                    match.game.getNextStartingSymbol();
            match.game = new GameState(startingSymbol);

            // Tao ID rieng cho van tai dau
            match.matchId = UUID.randomUUID().toString();

            // Reset trang thai luu lich su
            match.historySaved = false;
            match.historySaving = false;
            match.nextSaveAttemptAt = 0;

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

                            // Neu van da ket thuc nhung chua luu,
                            // tiep tuc thu ghi Firebase truoc khi xoa phong.
                            if (match.game.getWinner() != '-'
                                    && !match.historySaved) {

                                saveFinishedMatch(code, match);
                                continue;
                            }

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
        if (match.game.getWinner() != '-'
                && match.roomCode != null) {

            saveFinishedMatch(match.roomCode, match);
        }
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

        String[] fields = state.split("\\|", -1);

        if (fields.length != 12) {
            System.err.println(
                    "LOI STATE: Co " + fields.length
                            + " truong, can 12 truong"
            );
        }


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

        pendingAuth.remove(session.getId());
        sessionUsers.remove(session.getId());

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

    private void saveFinishedMatch(
            String roomCode,
            Match match) {

        // Chi luu khi tran da ket thuc
        char winner = match.game.getWinner();

        if (winner == '-') {
            return;
        }

        // Khong luu trung va khong gui hai yeu cau cung luc
        if (match.historySaved || match.historySaving) {
            return;
        }

        long now = System.currentTimeMillis();

        if (now < match.nextSaveAttemptAt) {
            return;
        }

        // Luu lai ma van dau hien tai
        final String matchId = match.matchId;

        try {
            Map<String, String> playerIds =
                    roomService.getPlayerIds(roomCode);

            Map<String, Object> data =
                    match.game.snapshot();

            String reason = String.valueOf(
                    data.get("reason")
            );

            match.historySaving = true;

            ApiFuture<Void> future =
                    matchHistoryService.saveMatch(
                            matchId,
                            roomCode,
                            playerIds.get("X"),
                            playerIds.get("O"),
                            winner,
                            reason
                    );

            // Nhan ket qua ghi Firebase
            ApiFutures.addCallback(
                    future,
                    new ApiFutureCallback<Void>() {

                        @Override
                        public void onSuccess(Void result) {
                            synchronized (match) {

                                // Bo qua callback cua van cu
                                if (!match.matchId.equals(matchId)) {
                                    return;
                                }

                                match.historySaved = true;
                                match.historySaving = false;

                                System.out.println(
                                        "Da luu lich su tran: "
                                                + matchId
                                );
                            }
                        }

                        @Override
                        public void onFailure(Throwable error) {
                            synchronized (match) {

                                if (!match.matchId.equals(matchId)) {
                                    return;
                                }

                                match.historySaving = false;

                                // Thu lai sau 5 giay
                                match.nextSaveAttemptAt =
                                        System.currentTimeMillis()
                                                + 5000;

                                System.err.println(
                                        "Loi luu Firebase: "
                                                + error.getMessage()
                                );
                            }
                        }
                    },
                    MoreExecutors.directExecutor()
            );

        } catch (Exception e) {
            match.historySaving = false;
            match.nextSaveAttemptAt =
                    System.currentTimeMillis() + 5000;

            System.err.println(
                    "Khong the luu tran: " + e.getMessage()
            );
        }
    }

}
