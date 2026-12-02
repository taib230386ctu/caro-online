
const SIZE = 15;

let board = [];
let currentPlayer = "X";
let gameOver = false;
let moveHistory = [];
let seconds = 0;

const boardElement = document.getElementById("board");
const turnElement = document.getElementById("turn");
const timerElement = document.getElementById("timer");
const messageElement = document.getElementById("message");

// Tao ban co
function createBoard() {
    boardElement.innerHTML = "";

    board = Array.from(
        { length: SIZE },
        () => Array(SIZE).fill("")
    );

    for (let row = 0; row < SIZE; row++) {
        for (let col = 0; col < SIZE; col++) {
            const cell = document.createElement("div");

            cell.className = "cell";
            cell.dataset.row = row;
            cell.dataset.col = col;

            cell.addEventListener("click", () => {
                makeMove(row, col);
            });

            boardElement.appendChild(cell);
        }
    }
}

// Lay o co
function getCell(row, col) {
    return boardElement.children[row * SIZE + col];
}

// Danh co
function makeMove(row, col) {
    if (gameOver || board[row][col] !== "") {
        return;
    }

    board[row][col] = currentPlayer;
    moveHistory.push({ row, col });

    const cell = getCell(row, col);
    cell.textContent = currentPlayer;
    cell.classList.add(currentPlayer.toLowerCase());

    const winningCells = checkWin(row, col);

    if (winningCells.length >= 5) {
        gameOver = true;

        winningCells.forEach(position => {
            getCell(position.row, position.col)
                .classList.add("win");
        });

        messageElement.textContent =
            "Người chơi " + currentPlayer + " chiến thắng!";

        turnElement.textContent = "Trận đấu kết thúc";
        return;
    }

    if (moveHistory.length === SIZE * SIZE) {
        gameOver = true;
        messageElement.textContent = "Trận đấu hòa!";
        turnElement.textContent = "Trận đấu kết thúc";
        return;
    }

    currentPlayer = currentPlayer === "X" ? "O" : "X";
    updateTurn();
}

// Kiem tra 5 quan lien tiep
function checkWin(row, col) {
    const directions = [
        [1, 0],
        [0, 1],
        [1, 1],
        [1, -1]
    ];

    for (const [dr, dc] of directions) {
        const cells = [{ row, col }];

        for (const sign of [1, -1]) {
            let r = row + dr * sign;
            let c = col + dc * sign;

            while (
                r >= 0 && r < SIZE &&
                c >= 0 && c < SIZE &&
                board[r][c] === currentPlayer
                ) {
                cells.push({ row: r, col: c });
                r += dr * sign;
                c += dc * sign;
            }
        }

        if (cells.length >= 5) {
            return cells;
        }
    }

    return [];
}

// Cap nhat luot choi
function updateTurn() {
    turnElement.textContent = "Lượt chơi: " + currentPlayer;

    document.getElementById("playerX")
        .classList.toggle("active", currentPlayer === "X");

    document.getElementById("playerO")
        .classList.toggle("active", currentPlayer === "O");
}

// Hoan tac
function undoMove() {
    if (gameOver || moveHistory.length === 0) {
        return;
    }

    const last = moveHistory.pop();

    board[last.row][last.col] = "";

    const cell = getCell(last.row, last.col);
    cell.textContent = "";
    cell.className = "cell";

    currentPlayer = currentPlayer === "X" ? "O" : "X";
    messageElement.textContent = "";

    updateTurn();
}

// Choi lai
function resetGame() {
    currentPlayer = "X";
    gameOver = false;
    moveHistory = [];
    seconds = 0;

    messageElement.textContent = "";

    createBoard();
    updateTurn();
    updateTimer();
}

// Dong ho
function updateTimer() {
    const minutes = Math.floor(seconds / 60);
    const remainingSeconds = seconds % 60;

    timerElement.textContent =
        String(minutes).padStart(2, "0") + ":" +
        String(remainingSeconds).padStart(2, "0");
}

setInterval(() => {
    if (!gameOver && moveHistory.length > 0) {
        seconds++;
        updateTimer();
    }
}, 1000);

// Khoi dong game
resetGame();
