package com.caro.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GameStateTest {

    @Test
    void startsWithTheSelectedPlayer() {
        GameState game = new GameState('O');

        assertEquals('O', game.getTurn());
        assertEquals("O", game.snapshot().get("turn"));
    }

    @Test
    void loserStartsTheNextGame() {
        GameState xWins = new GameState();
        finishWithWinner(xWins, 'X');

        GameState oWins = new GameState();
        finishWithWinner(oWins, 'O');

        assertEquals('O', xWins.getNextStartingSymbol());
        assertEquals('X', oWins.getNextStartingSymbol());
    }

    @Test
    void drawAlternatesTheStartingPlayer() {
        GameState game = new GameState('O');
        game.finish('D', "draw");

        assertEquals('X', game.getNextStartingSymbol());
    }

    private void finishWithWinner(GameState game, char winner) {
        game.finish(winner, "test");
    }
}
