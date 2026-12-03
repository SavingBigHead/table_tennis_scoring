package cn.meng.pingpong;

import java.util.Random;

public final class MatchTest {
    private static int assertions;
    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    private static Match match(int bestOf, int target) {
        return new Match("test", "A", "B", bestOf, target, 0, 100);
    }
    private static void points(Match m, int player, int count) {
        for (int i = 0; i < count; i++) check(m.addPoint(player), "Point accepted");
    }
    private static void deuceAndServe() {
        Match m = match(3, 11);
        check(m.server() == 0, "A serves first");
        m.addPoint(0); check(m.server() == 0, "First pair of serves");
        m.addPoint(1); check(m.server() == 1, "Switch after two points");
        for (int i = 0; i < 9; i++) { m.addPoint(0); m.addPoint(1); }
        check(m.points[0] == 10 && m.points[1] == 10 && m.isDeuce(), "10 all");
        check(m.server() == 0, "A at 10 all");
        m.addPoint(0);
        check(!m.gameOver && m.isGamePoint(0) && m.server() == 1, "11-10 continues and switches serve");
        m.addPoint(1); check(!m.gameOver && m.server() == 0, "11 all continues");
        points(m, 0, 2);
        check(m.gameOver && m.games.get(0)[0] == 13 && m.games.get(0)[1] == 11, "13-11 win");
        check(!m.addPoint(1), "Cannot score between games");
        check(m.nextGame() && m.currentGame() == 2 && m.server() == 1, "Next game alternates first server");
        check(m.undo(), "Undo across boundary");
        check(m.currentGame() == 1 && m.points[0] == 12 && m.points[1] == 11 && m.wins[0] == 0, "Undo recovers prior game");
    }
    private static void matchCompletion() {
        Match m = match(3, 11);
        points(m, 0, 11); check(m.wins[0] == 1 && !m.complete, "First game");
        m.nextGame(); points(m, 1, 11); check(m.wins[1] == 1 && !m.complete, "Tied games");
        m.nextGame(); points(m, 0, 11);
        check(m.complete && m.winner() == 0 && m.endedAt > 0, "Match win");
        check(!m.nextGame() && !m.addPoint(0), "Match is closed");
        m.undo(); check(!m.complete && m.wins[0] == 1 && m.points[0] == 10 && m.endedAt == 0, "Undo match-winning point");
        m.addPoint(1); m.addPoint(0); check(m.complete && m.games.size() == 3, "Corrected match finish");
        while (m.undo()) {}
        check(m.actions.isEmpty() && m.games.isEmpty() && m.points[0] == 0 && m.points[1] == 0, "Undo to empty match");
    }
    private static void twentyOne() {
        Match m = match(1, 21);
        points(m, 0, 5); check(m.server() == 1, "21-point changes every five");
        points(m, 1, 5); check(m.server() == 0, "Second five serves");
        for (int i = 0; i < 15; i++) { m.addPoint(0); m.addPoint(1); }
        check(m.isDeuce() && m.server() == 0, "20 all");
        m.addPoint(1); check(m.server() == 1 && !m.gameOver, "21-20 continues");
        m.addPoint(1); check(m.complete && m.points[1] == 22 && m.winner() == 1, "22-20 win");
    }
    private static void replayAndInvariants() {
        Random random = new Random(77);
        for (int run = 0; run < 60; run++) {
            Match m = match(run % 2 == 0 ? 7 : 5, run % 3 == 0 ? 21 : 11);
            while (!m.complete) {
                if (m.gameOver) m.nextGame();
                else m.addPoint(random.nextInt(2));
                check(m.points[0] >= 0 && m.points[1] >= 0, "Nonnegative scores");
                check(m.wins[0] + m.wins[1] == m.games.size(), "Games equal wins");
                for (int[] game : m.games) check(Math.max(game[0], game[1]) >= m.target && Math.abs(game[0] - game[1]) >= 2, "Legal completed game");
            }
            Match copy = match(m.bestOf, m.target); copy.actions.addAll(m.actions); copy.replay();
            check(copy.complete && copy.winner() == m.winner() && copy.games.size() == m.games.size(), "Replay restores result");
            for (int i = 0; i < 30 && !m.actions.isEmpty(); i++) m.undo();
            check(!m.complete, "Undo randomized match");
        }
        Match b = new Match("second", "A", "B", 1, 11, 1, 0);
        check(b.server() == 1, "B can serve first");
        check(!b.addPoint(-1) && !b.addPoint(2) && !b.nextGame() && !b.undo(), "Reject invalid input");
    }
    public static void main(String[] args) {
        deuceAndServe(); matchCompletion(); twentyOne(); replayAndInvariants();
        System.out.println("Passed " + assertions + " assertions: scoring, deuce, service, match completion, replay and undo.");
    }
}
