
package com.caro.controller;

import com.caro.ai.AIPlayer;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/ai")
public class AIController {

    private static final int SIZE = 20;

    private final AIPlayer aiPlayer;

    public AIController(AIPlayer aiPlayer) {
        this.aiPlayer = aiPlayer;
    }

    // Du lieu frontend gui len
    public record MoveRequest(
            String[] board,
            String difficulty
    ) {}

    // Ket qua AI tra ve
    public record MoveResponse(
            int row,
            int col
    ) {}

    @PostMapping("/move")
    public MoveResponse getAIMove(
            @RequestBody MoveRequest request) {

        if (request == null ||
                request.board() == null ||
                request.board().length != SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ban co khong hop le"
            );
        }

        char[][] board = new char[SIZE][SIZE];

        int xCount = 0;
        int oCount = 0;

        // Chuyen du lieu frontend thanh mang Java
        for (int r = 0; r < SIZE; r++) {

            String row = request.board()[r];

            if (row == null || row.length() != SIZE) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Hang co khong hop le"
                );
            }

            for (int c = 0; c < SIZE; c++) {
                char value = row.charAt(c);

                if (value == '.') {
                    board[r][c] = '\0';
                } else if (value == 'X' || value == 'O') {
                    board[r][c] = value;

                    if (value == 'X') xCount++;
                    else oCount++;

                } else {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Quan co khong hop le"
                    );
                }
            }
        }

        // Nguoi choi X phai vua danh
        if (xCount != oCount + 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Chua den luot AI"
            );
        }

        String difficulty = request.difficulty() == null
                ? "MEDIUM"
                : request.difficulty().toUpperCase(
                java.util.Locale.ROOT);

        if (!difficulty.equals("EASY") &&
                !difficulty.equals("MEDIUM") &&
                !difficulty.equals("HARD")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Do kho khong hop le"
            );
        }

        int[] move = aiPlayer.findBestMove(
                board, difficulty
        );

        if (move == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Khong con o trong"
            );
        }

        return new MoveResponse(move[0], move[1]);
    }
}
