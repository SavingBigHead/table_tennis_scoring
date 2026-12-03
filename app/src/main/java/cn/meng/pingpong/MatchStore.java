package cn.meng.pingpong;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Active match and history are committed together so a finished match cannot be lost or duplicated. */
public final class MatchStore {
    private final SharedPreferences prefs;
    public Match active;
    public final List<Match> history = new ArrayList<>();
    public int theme; // 0 system, 1 light, 2 dark
    public int colorScheme; // Independent of light/dark mode; 0 follows the wallpaper.
    public boolean recoveryWarning;

    public MatchStore(Context context) {
        prefs = context.getSharedPreferences("pingpong_v1", Context.MODE_PRIVATE);
        theme = prefs.getInt("theme", 0);
        colorScheme = prefs.getInt("color_scheme", Palette.DYNAMIC);
        if (colorScheme < 0 || colorScheme >= Palette.NAMES.length) colorScheme = Palette.DYNAMIC;
        try {
            JSONObject data = new JSONObject(prefs.getString("data", "{}"));
            if (data.has("active")) active = decode(data.getJSONObject("active"));
            JSONArray entries = data.optJSONArray("history");
            if (entries != null) for (int i = 0; i < entries.length(); i++) {
                try { history.add(decode(entries.getJSONObject(i))); }
                catch (Exception ignored) { recoveryWarning = true; }
            }
        } catch (Exception ignored) { recoveryWarning = true; }
        if (active == null) active = fresh("选手 A", "选手 B", 5, 11, 0);
    }

    public static Match fresh(String a, String b, int bestOf, int target, int firstServer) {
        return new Match(java.util.UUID.randomUUID().toString(), a, b, bestOf, target, firstServer,
                System.currentTimeMillis());
    }

    public boolean save() {
        try {
            for (int i = history.size() - 1; i >= 0; i--) {
                if (history.get(i).id.equals(active.id)) history.remove(i);
            }
            if (active.complete) history.add(0, decode(encode(active)));
            JSONObject data = new JSONObject();
            data.put("active", encode(active));
            JSONArray entries = new JSONArray();
            for (Match match : history) entries.put(encode(match));
            data.put("history", entries);
            return prefs.edit().putString("data", data.toString()).putInt("theme", theme)
                    .putInt("color_scheme", colorScheme).commit();
        } catch (Exception error) { return false; }
    }

    public boolean newMatch(Match match) {
        if (active.hasPoints() && !active.complete) {
            active.endedAt = System.currentTimeMillis();
            try { history.add(0, decode(encode(active))); }
            catch (Exception error) { return false; }
        }
        active = match;
        return save();
    }

    public boolean delete(String id) {
        // If deleting the displayed completed match, also start a fresh match so save cannot recreate it.
        if (active.id.equals(id) && active.complete) {
            active = fresh(active.names[0], active.names[1], active.bestOf, active.target, active.firstServer);
        }
        for (int i = history.size() - 1; i >= 0; i--) if (history.get(i).id.equals(id)) history.remove(i);
        return save();
    }

    static JSONObject encode(Match match) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", match.id).put("a", match.names[0]).put("b", match.names[1]);
        o.put("bestOf", match.bestOf).put("target", match.target).put("firstServer", match.firstServer);
        o.put("start", match.startedAt).put("end", match.endedAt).put("swapped", match.swapped);
        JSONArray actions = new JSONArray();
        for (int action : match.actions) actions.put(action);
        return o.put("actions", actions);
    }

    static Match decode(JSONObject o) throws Exception {
        Match match = new Match(o.getString("id"), o.getString("a"), o.getString("b"),
                o.getInt("bestOf"), o.getInt("target"), o.getInt("firstServer"), o.getLong("start"));
        match.endedAt = o.optLong("end");
        match.swapped = o.optBoolean("swapped");
        JSONArray actions = o.getJSONArray("actions");
        for (int i = 0; i < actions.length(); i++) match.actions.add(actions.getInt(i));
        match.replay();
        return match;
    }
}
