package mat.unical.it.embasp.samegame;

import java.util.*;


public class BTAwaaz implements AIStrategy {

    private static final int MAX_DEPTH       = 12;   
    private static final int MOVE_LIMIT      = 6;  
    private static final long TIME_LIMIT_MS  = 1000;
    
    private int   bestScore;
    private int[] bestFirstMove;
    private long  startTime;

    @Override
    public int[] getMove(char[][] board) {
        bestScore     = Integer.MIN_VALUE;
        bestFirstMove = null;
        startTime     = System.currentTimeMillis();

        List<int[]> moves = getSortedMoves(board);
        if (moves.isEmpty()) return null;

        if (moves.size() == 1) return moves.get(0);

        for (int[] move : moves) {
            if (timedOut()) break;
            char[][] copy = GameEngine.copyBoard(board);
            int gained = scoreOf(copy, move[0], move[1]);
            GameEngine.simulateMove(copy, move[0], move[1]);

            int bound = gained + upperBound(copy);
            if (bound <= bestScore){ 
                continue;  
            }
            int total = dfs(copy, gained, 1); 
            if (total > bestScore) {
                bestScore     = total;
                bestFirstMove = move;
            }
        }

        return bestFirstMove;
    }

    private int dfs(char[][] board, int scoreAccum, int depth) {
        if (timedOut()) return scoreAccum;
        if (depth >= MAX_DEPTH) return scoreAccum + upperBound(board);

        List<int[]> moves = getSortedMoves(board);
        if (moves.isEmpty()) return scoreAccum;  

        int best = scoreAccum;  // keeping current score is always an option

        int explored = 0;
        for (int[] move : moves) {
            if (timedOut()) break;
            if (explored++ >= MOVE_LIMIT) break;

            int gained = scoreOf(board, move[0], move[1]);
            int optimisticTotal = scoreAccum + gained + upperBound(board);
            if (optimisticTotal <= bestScore) continue; 
            if (optimisticTotal <= best)      continue; 
            char[][] copy = GameEngine.copyBoard(board);
            GameEngine.simulateMove(copy, move[0], move[1]);

            int result = dfs(copy, scoreAccum + gained, depth + 1);
            if (result > best) best = result;
        }

        return best;
    }

    private int upperBound(char[][] board) {
         Map<Character, Integer> colorCount = new HashMap<>();
        for (char[] row : board)
            for (char c : row)
                if (c != '0')
                    colorCount.merge(c, 1, Integer::sum);

        int bound = 0;
        for (int count : colorCount.values())
            if (count >= 2)
                bound += (int) Math.pow(count - 1, 2);
        return bound;
    }

    private List<int[]> getSortedMoves(char[][] board) {
        List<int[]> moves = GameEngine.getAllMoves(board);
        moves.sort((a, b) -> Integer.compare(b[2], a[2]));
        return moves;
    }

    private int scoreOf(char[][] board, int r, int c) {
        if (r < 0 || r >= board.length || c < 0 || c >= board[0].length) return 0;
        if (board[r][c] == '0') return 0;
        int size = GameEngine.findBlock(board, r, c, board[r][c]).size();
        return (int) Math.pow(size - 1, 2);
    }

    private boolean timedOut() {
        return System.currentTimeMillis() - startTime >= TIME_LIMIT_MS;
    }
}