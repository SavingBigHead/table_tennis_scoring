package cn.meng.pingpong;

import java.util.ArrayList;
import java.util.List;

/** The point log is authoritative: undo replays it, including game transitions. */
public final class Match {
    public static final int NEXT_GAME = 2;
    public final String id;
    public final String[] names;
    public final int bestOf, target, firstServer;
    public final long startedAt;
    public long endedAt;
    public boolean swapped;
    public final List<Integer> actions = new ArrayList<>();
    public final List<int[]> games = new ArrayList<>();
    public final int[] points = new int[2];
    public final int[] wins = new int[2];
    public boolean gameOver, complete;

    public Match(String id, String a, String b, int bestOf, int target, int firstServer, long startedAt) {
        if ((bestOf != 1 && bestOf != 3 && bestOf != 5 && bestOf != 7)
                || (target != 11 && target != 21) || firstServer < 0 || firstServer > 1) {
            throw new IllegalArgumentException("Invalid match rules");
        }
        this.id = id;
        this.names = new String[]{a, b};
        this.bestOf = bestOf;
        this.target = target;
        this.firstServer = firstServer;
        this.startedAt = startedAt;
    }

    public boolean addPoint(int player) {
        if (player < 0 || player > 1 || gameOver || complete) return false;
        actions.add(player);
        replay();
        if (complete) endedAt = System.currentTimeMillis();
        return true;
    }

    public boolean nextGame() {
        if (!gameOver || complete) return false;
        actions.add(NEXT_GAME);
        replay();
        return true;
    }

    /** Remove the last point; crossing a game boundary returns to that game. */
    public boolean undo() {
        while (!actions.isEmpty() && actions.get(actions.size() - 1) == NEXT_GAME) {
            actions.remove(actions.size() - 1);
        }
        if (actions.isEmpty()) return false;
        actions.remove(actions.size() - 1);
        endedAt = 0;
        replay();
        return true;
    }

    public void replay() {
        games.clear();
        points[0] = points[1] = wins[0] = wins[1] = 0;
        gameOver = complete = false;
        for (int action : actions) {
            if (action == NEXT_GAME) {
                if (!gameOver || complete) throw new IllegalStateException("Invalid game transition");
                points[0] = points[1] = 0;
                gameOver = false;
            } else {
                if (action < 0 || action > 1 || gameOver) throw new IllegalStateException("Invalid point");
                points[action]++;
                if (points[action] >= target && points[action] - points[1 - action] >= 2) {
                    games.add(new int[]{points[0], points[1]});
                    wins[action]++;
                    gameOver = true;
                    complete = wins[action] == bestOf / 2 + 1;
                }
            }
        }
    }

    public int currentGame() { return gameOver ? games.size() : games.size() + 1; }
    public int server() {
        int starter = (firstServer + currentGame() - 1) % 2;
        int total = points[0] + points[1];
        int deuceAt = 2 * (target - 1);
        // Standard 11-point games switch every two serves; 21-point games every five.
        int interval = target == 21 ? 5 : 2;
        int turns = total >= deuceAt ? deuceAt / interval + total - deuceAt : total / interval;
        return (starter + turns) % 2;
    }
    public boolean isDeuce() { return !gameOver && points[0] >= target - 1 && points[1] >= target - 1; }
    public boolean isGamePoint(int player) {
        return !gameOver && points[player] >= target - 1 && points[player] > points[1 - player];
    }
    public int winner() { return complete ? (wins[0] > wins[1] ? 0 : 1) : -1; }
    public boolean hasPoints() { return !actions.isEmpty(); }
}
