package mat.unical.it.embasp.samegame;

import java.util.*;

public class TopKDACStrategy implements AIStrategy {

    private static final int TOP_K = 3;     
    private static final int MAX_DEPTH = 7; 


    @Override
    public int[] getMove(char[][] board) {

        List<int[]> moves = GameEngine.getAllMoves(board);
        if (moves.isEmpty())
            return null;
        sortMovesDescending(moves);

        int bestScore = Integer.MIN_VALUE;
        int[] bestMove = null;
        int limit = Math.min(TOP_K, moves.size());
        for (int i = 0; i < limit; i++) {
            int[] move = moves.get(i);
            char[][] clone = GameEngine.copyBoard(board);
            GameEngine.simulateMove(clone, move[0], move[1]);
            int futureScore = recursiveTopK(clone, 1);
            int totalScore = move[2] + futureScore;
            if (totalScore > bestScore) {
                bestScore = totalScore;
                bestMove = move;
            }
        }

        return bestMove;
    }

    private int recursiveTopK(char[][] board, int depth) {
        if (depth >= MAX_DEPTH || GameEngine.isGameOver(board))
            return 0;

        List<int[]> moves = GameEngine.getAllMoves(board);
        if (moves.isEmpty())
            return 0;
        sortMovesDescending(moves);
        int bestScore = 0;

        int limit = Math.min(TOP_K, moves.size());
        for (int i = 0; i < limit; i++) {
            int[] move = moves.get(i);
            char[][] clone = GameEngine.copyBoard(board);
            GameEngine.simulateMove(clone, move[0], move[1]);
            int score = move[2] + recursiveTopK(clone, depth + 1);
            if (score > bestScore)
                bestScore = score;
        }

        return bestScore;
    }
    private void sortMovesDescending(List<int[]> moves) {
        moves.sort((a, b) -> b[2] - a[2]);

    }

}