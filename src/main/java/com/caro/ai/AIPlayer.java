
package com.caro.ai;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
public class AIPlayer {

    private static final int SIZE = 20;

    private final Random random = new Random();

    private static final int[][] DIRECTIONS = {
            {1, 0},
            {0, 1},
            {1, 1},
            {1, -1}
    };

    // Tra ve vi tri AI muon danh
    public int[] findBestMove(char[][] board, String difficulty) {

        if (board == null || board.length != SIZE) {
            throw new IllegalArgumentException("Ban co khong hop le");
        }

        for (char[] row : board) {
            if (row == null || row.length != SIZE) {
                throw new IllegalArgumentException("Ban co khong hop le");
            }
        }

        List<int[]> candidates = new ArrayList<>();

        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {

                if (board[r][c] == '\0'
                        && hasNeighbor(board, r, c)) {
                    candidates.add(new int[]{r, c});
                }
            }
        }

        // Neu ban co trong, danh giua ban
        if (candidates.isEmpty()) {
            if (board[SIZE / 2][SIZE / 2] == '\0') {
                return new int[]{SIZE / 2, SIZE / 2};
            }

            // Khong con o trong
            return null;
        }

        // AI de: danh ngau nhien gan cac quan co

        if ("EASY".equalsIgnoreCase(difficulty)) {

            // 1. Neu AI co the thang ngay, uu tien thang
            for (int[] move : candidates) {
                int attack = evaluate(
                        board, move[0], move[1], 'O');

                if (attack >= 100000) {
                    return move;
                }
            }

            // 2. Neu nguoi choi sap thang, co 70% chan
            for (int[] move : candidates) {
                int defense = evaluate(
                        board, move[0], move[1], 'X');

                if (defense >= 100000 &&
                        random.nextDouble() < 0.7) {
                    return move;
                }
            }

            // 3. Cac nuoc con lai: chon ngau nhien
            // trong nhung vi tri co kha nang tan cong
            List<int[]> goodMoves = new ArrayList<>();

            for (int[] move : candidates) {
                int attack = evaluate(
                        board, move[0], move[1], 'O');

                int defense = evaluate(
                        board, move[0], move[1], 'X');

                if (attack >= 100 || defense >= 100) {
                    goodMoves.add(move);
                }
            }

            if (!goodMoves.isEmpty()) {
                return goodMoves.get(
                        random.nextInt(goodMoves.size()));
            }

            return candidates.get(
                    random.nextInt(candidates.size()));
        }


        // Trung binh va kho: danh gia nuoc di
        int bestScore = Integer.MIN_VALUE;
        int[] bestMove = null;

        for (int[] move : candidates) {
            int r = move[0];
            int c = move[1];

            int attack = evaluate(board, r, c, 'O');
            int defense = evaluate(board, r, c, 'X');

            int score;

            if ("HARD".equalsIgnoreCase(difficulty)) {
                score = attack * 2 + defense * 2;
            } else {
                score = attack * 2 + defense;
            }

            // Uu tien thang ngay
            if (attack >= 100000) {
                score = 1000000;
            }
            // Neu doi thu sap thang, phai chan
            else if (defense >= 100000) {
                score = 500000;
            }

            // Uu tien gan trung tam khi bang diem
            int center = SIZE / 2;
            score -= Math.abs(r - center);
            score -= Math.abs(c - center);

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
        }

        return bestMove;
    }

    // Kiem tra o co gan quan co khac khong
    private boolean hasNeighbor(char[][] board, int r, int c) {

        for (int dr = -2; dr <= 2; dr++) {
            for (int dc = -2; dc <= 2; dc++) {

                int nr = r + dr;
                int nc = c + dc;

                if (nr >= 0 && nr < SIZE
                        && nc >= 0 && nc < SIZE
                        && board[nr][nc] != '\0') {
                    return true;
                }
            }
        }

        return false;
    }

    // Danh gia mot vi tri
    private int evaluate(
            char[][] board, int r, int c, char player) {

        int totalScore = 0;

        for (int[] direction : DIRECTIONS) {

            int dr = direction[0];
            int dc = direction[1];

            int count = 1;
            int openEnds = 0;

            // Huong duong
            int nr = r + dr;
            int nc = c + dc;

            while (inside(nr, nc)
                    && board[nr][nc] == player) {
                count++;
                nr += dr;
                nc += dc;
            }

            if (inside(nr, nc) && board[nr][nc] == '\0') {
                openEnds++;
            }

            // Huong am
            nr = r - dr;
            nc = c - dc;

            while (inside(nr, nc)
                    && board[nr][nc] == player) {
                count++;
                nr -= dr;
                nc -= dc;
            }

            if (inside(nr, nc) && board[nr][nc] == '\0') {
                openEnds++;
            }

            totalScore += calculateScore(count, openEnds);
        }

        return totalScore;
    }

    // Tinh diem dua tren so quan lien tiep
    private int calculateScore(int count, int openEnds) {

        if (count >= 5) return 100000;

        if (count == 4) {
            return openEnds == 2 ? 10000 : 2000;
        }

        if (count == 3) {
            return openEnds == 2 ? 1000 : 200;
        }

        if (count == 2) {
            return openEnds == 2 ? 100 : 20;
        }

        return 1;
    }

    private boolean inside(int r, int c) {
        return r >= 0 && r < SIZE
                && c >= 0 && c < SIZE;
    }
}
