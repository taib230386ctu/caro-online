
package com.caro.model;

import java.util.LinkedHashMap;
import java.util.Map;

public class GameState {

    public static final int SIZE = 20;

    // Moi nguoi co 180 giay = 5 phut
    public static final int TURN_SECONDS = 60;

    private int turnSeconds = TURN_SECONDS;

    private final char[][] board = new char[SIZE][SIZE];

    private final char startingSymbol;
    private char turn;
    private char winner = '-';

    private String reason = "";

    private int moves = 0;

    public GameState() {
        this('X');
    }

    public GameState(char startingSymbol) {
        if (startingSymbol != 'X' && startingSymbol != 'O') {
            throw new IllegalArgumentException(
                    "Ky hieu bat dau khong hop le");
        }

        this.startingSymbol = startingSymbol;
        this.turn = startingSymbol;
    }

    // Xu ly danh co
    public void play(char symbol, int row, int col) {

        if (winner != '-') {
            throw new IllegalStateException(
                    "Tran dau da ket thuc");
        }

        if (symbol != turn) {
            throw new IllegalStateException(
                    "Chua den luot cua ban");
        }

        if (row < 0 || row >= SIZE ||
                col < 0 || col >= SIZE) {
            throw new IllegalArgumentException(
                    "Vi tri khong hop le");
        }

        if (board[row][col] != '\0') {
            throw new IllegalStateException(
                    "O nay da duoc danh");
        }

        board[row][col] = symbol;
        moves++;

        if (checkWin(row, col, symbol)) {
            winner = symbol;
            reason = "5 quan lien tiep";

        } else if (moves == SIZE * SIZE) {
            winner = 'D';
            reason = "Ban co day";

        } else {
            turn = (turn == 'X') ? 'O' : 'X';

            // Moi luot moi duoc 60 giay
            turnSeconds = TURN_SECONDS;
        }
    }

    // Tru 1 giay cua nguoi dang den luot


    public void tick() {

        if (winner != '-') {
            return;
        }

        if (turnSeconds > 0) {
            turnSeconds--;
        }

        // Het 60 giay ma chua danh
        if (turnSeconds == 0) {

            char opponent = turn == 'X' ? 'O' : 'X';

            finish(
                    opponent,
                    "Nguoi choi " + turn
                            + " het 60 giay cho mot nuoc di"
            );
        }
    }



    // Ket thuc tran dau
    public void finish(char winningSymbol, String explanation) {

        if (winner != '-') return;

        winner = winningSymbol;
        reason = explanation;
    }

    public char getWinner() {
        return winner;
    }

    public char getTurn() {
        return turn;
    }

    public char getNextStartingSymbol() {
        if (winner == 'X') return 'O';
        if (winner == 'O') return 'X';
        return startingSymbol == 'X' ? 'O' : 'X';
    }

    // Lay trang thai tran dau
    public Map<String, Object> snapshot() {

        StringBuilder cells = new StringBuilder(SIZE * SIZE);

        for (char[] row : board) {
            for (char cell : row) {
                cells.append(cell == '\0' ? '.' : cell);
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();

        data.put("type", "STATE");
        data.put("board", cells.toString());

        data.put("turn", String.valueOf(turn));
        data.put("winner", String.valueOf(winner));
        data.put("reason", reason);


        data.put("turnSeconds", turnSeconds);

        return data;
    }

    // Kiem tra 5 quan lien tiep
    private boolean checkWin(int r, int c, char symbol) {

        int[][] directions = {
                {1, 0},
                {0, 1},
                {1, 1},
                {1, -1}
        };

        for (int[] d : directions) {

            int count = 1
                    + count(r, c, d[0], d[1], symbol)
                    + count(r, c, -d[0], -d[1], symbol);

            if (count >= 5) {
                return true;
            }
        }

        return false;
    }

    // Dem quan co theo mot huong
    private int count(
            int r, int c, int dr, int dc, char symbol) {

        int total = 0;

        for (r += dr, c += dc;
             r >= 0 && r < SIZE &&
                     c >= 0 && c < SIZE;
             r += dr, c += dc) {

            if (board[r][c] != symbol) {
                break;
            }

            total++;
        }

        return total;
    }
}
