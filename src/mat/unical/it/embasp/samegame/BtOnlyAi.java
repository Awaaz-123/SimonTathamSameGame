package mat.unical.it.embasp.samegame;

import java.util.*;

/**
 * Branch & Bound Backtracking AI for SameGame — Full Board Solver.
 *
 * Strategy:
 *  - Runs iterative B&B DFS to find the best COMPLETE sequence of moves.
 *  - At each node, computes an UPPER BOUND on remaining achievable score.
 *  - Prunes any branch where (currentScore + upperBound) <= bestScoreFound.
 *  - Move ordering: tries largest groups first (best-first within each level).
 *  - getMove() returns moves one at a time (called repeatedly by the game loop),
 *    but internally pre-computes the full planned sequence on the first call,
 *    then replays it move-by-move on subsequent calls.
 */
public class BtOnlyAi implements AIStrategy {

    // ── Tuning knobs ─────────────────────────────────────────────────────────
    private static final int  MAX_DEPTH      = 15;   // search horizon (moves ahead)
    private static final int  MOVE_LIMIT     = 6;    // max branches per node (beam width)
    private static final long TIME_LIMIT_MS  = 4000; // hard cutoff in milliseconds
    // ─────────────────────────────────────────────────────────────────────────

    /** Pre-computed move plan; consumed one move at a time by getMove(). */
    private final Deque<int[]> moveQueue = new ArrayDeque<>();

    /** Board snapshot taken when the plan was built — used to detect stale plans. */
    private char[][] plannedBoardState = null;

    // ── Public entry point ────────────────────────────────────────────────────
    @Override
    public int[] getMove(char[][] board) {
        // If the queue is empty OR the board changed unexpectedly, replan.
        if (moveQueue.isEmpty() || !boardEquals(board, plannedBoardState)) {
            replan(board);
        }

        // Return next pre-computed move (if any).
        return moveQueue.isEmpty() ? null : moveQueue.poll();
    }

    // ── Build (or rebuild) the full move plan ─────────────────────────────────
    private void replan(char[][] board) {
        moveQueue.clear();

        List<int[]> sequence = solve(board);
        moveQueue.addAll(sequence);

        // Snapshot the board so we can detect drift on next call.
        plannedBoardState = GameEngine.copyBoard(board);
    }

    // ── Solve: find the best complete sequence via B&B DFS ───────────────────
    private List<int[]> solve(char[][] board) {
        long startTime = System.currentTimeMillis();

        // bestScore / bestSequence are shared across the whole search.
        int[]          bestScoreHolder   = { Integer.MIN_VALUE };
        List<int[]>    bestSequence      = new ArrayList<>();

        List<int[]> moves = getSortedMoves(board);
        if (moves.isEmpty()) return bestSequence;

        for (int[] move : moves) {
            if (timedOut(startTime)) break;

            char[][] copy  = GameEngine.copyBoard(board);
            int      gained = scoreOf(copy, move[0], move[1]);
            GameEngine.simulateMove(copy, move[0], move[1]);

            // Prune at root level.
            int bound = gained + upperBound(copy);
            if (bound <= bestScoreHolder[0]) continue;

            List<int[]> path = new ArrayList<>();
            path.add(move);

            dfs(copy, gained, 1, path, bestScoreHolder, bestSequence, startTime);
        }

        // If no sequence was found at all, fall back to greedy first move.
        if (bestSequence.isEmpty() && !moves.isEmpty()) {
            bestSequence.add(moves.get(0));
        }

        return bestSequence;
    }

    // ── Core DFS with B&B pruning ─────────────────────────────────────────────
    private void dfs(
            char[][] board,
            int      scoreAccum,
            int      depth,
            List<int[]> path,
            int[]       bestScoreHolder,   // [0] = best total score seen so far
            List<int[]> bestSequence,      // best complete sequence seen so far
            long        startTime) {

        if (timedOut(startTime)) return;

        List<int[]> moves = getSortedMoves(board);

        // Terminal node: no more moves → evaluate complete sequence.
        if (moves.isEmpty()) {
            if (scoreAccum > bestScoreHolder[0]) {
                bestScoreHolder[0] = scoreAccum;
                bestSequence.clear();
                bestSequence.addAll(path);
            }
            return;
        }

        // Depth limit: use upper bound as optimistic estimate of remaining value.
        if (depth >= MAX_DEPTH) {
            int optimistic = scoreAccum + upperBound(board);
            if (optimistic > bestScoreHolder[0]) {
                bestScoreHolder[0] = optimistic;
                bestSequence.clear();
                bestSequence.addAll(path);
            }
            return;
        }

        int explored = 0;
        for (int[] move : moves) {
            if (timedOut(startTime)) break;
            if (explored++ >= MOVE_LIMIT) break;

            int gained = scoreOf(board, move[0], move[1]);

            // Upper-bound prune: even perfect play from here can't beat global best.
            int optimisticTotal = scoreAccum + gained + upperBound(board);
            if (optimisticTotal <= bestScoreHolder[0]) continue;

            char[][] copy = GameEngine.copyBoard(board);
            GameEngine.simulateMove(copy, move[0], move[1]);

            path.add(move);
            dfs(copy, scoreAccum + gained, depth + 1, path, bestScoreHolder, bestSequence, startTime);
            path.remove(path.size() - 1);   // backtrack
        }
    }

    // ── Upper bound: treat each color as one removable super-group ───────────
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

    // ── Get all valid moves, sorted largest group first ───────────────────────
    private List<int[]> getSortedMoves(char[][] board) {
        List<int[]> moves = GameEngine.getAllMoves(board);
        // getAllMoves stores group size score at index [2]; sort descending.
        moves.sort((a, b) -> Integer.compare(b[2], a[2]));
        return moves;
    }

    // ── Score of removing the group at (r,c) ─────────────────────────────────
    private int scoreOf(char[][] board, int r, int c) {
        if (r < 0 || r >= board.length || c < 0 || c >= board[0].length) return 0;
        if (board[r][c] == '0') return 0;
        int size = GameEngine.findBlock(board, r, c, board[r][c]).size();
        return (int) Math.pow(size - 1, 2);
    }

    // ── Wall-clock timeout guard ──────────────────────────────────────────────
    private boolean timedOut(long startTime) {
        return System.currentTimeMillis() - startTime >= TIME_LIMIT_MS;
    }

    // ── Board equality check (to detect stale plan) ───────────────────────────
    private boolean boardEquals(char[][] a, char[][] b) {
        if (b == null) return false;
        if (a.length != b.length || a[0].length != b[0].length) return false;
        for (int i = 0; i < a.length; i++)
            if (!Arrays.equals(a[i], b[i])) return false;
        return true;
    }
}