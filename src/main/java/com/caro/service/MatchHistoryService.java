
package com.caro.service;

import com.google.api.core.ApiFuture;
import com.google.firebase.FirebaseApp;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class MatchHistoryService {

    private final DatabaseReference matchesRef;

    public MatchHistoryService(FirebaseApp firebaseApp) {

        FirebaseDatabase database =
                FirebaseDatabase.getInstance(firebaseApp);

        this.matchesRef =
                database.getReference("matches");
    }

    // Luu ket qua tran dau Online
    public ApiFuture<Void> saveMatch(
            String matchId,
            String roomCode,
            String playerXUid,
            String playerOUid,
            char winner,
            String reason
    ) {

        // Kiem tra ket qua
        if (winner != 'X' &&
                winner != 'O' &&
                winner != 'D') {

            throw new IllegalArgumentException(
                    "Ket qua tran dau khong hop le"
            );
        }

        if (matchId == null || matchId.isBlank()
                || roomCode == null || roomCode.isBlank()
                || playerXUid == null || playerXUid.isBlank()
                || playerOUid == null || playerOUid.isBlank()) {

            throw new IllegalArgumentException(
                    "Thieu thong tin tran dau"
            );
        }

        // Tao du lieu luu vao Firebase
        Map<String, Object> match = new HashMap<>();

        match.put("roomCode", roomCode);
        match.put("playerXUid", playerXUid);
        match.put("playerOUid", playerOUid);

        match.put("winner", String.valueOf(winner));

        match.put(
                "reason",
                reason == null ? "" : reason
        );

        // Thoi gian do Firebase Server ghi nhan
        match.put(
                "finishedAt",
                ServerValue.TIMESTAMP
        );

        // Su dung matchId on dinh cho moi van dau
        // Khong dung roomCode lam ID vi co tai dau
        return matchesRef
                .child(matchId)
                .setValueAsync(match);
    }
}
