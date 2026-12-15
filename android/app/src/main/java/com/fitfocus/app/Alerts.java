package com.fitfocus.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.app.Notification;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.NumberFormat;
import java.util.Locale;

/** Checks the cheer wall in the background and shows an alert for the other person's updates. */
final class Alerts {
    static final String PREFS = "ff_alerts", CHANNEL = "cheers";
    static final int JOB_ID = 2808;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static void schedule(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_ID) return;
        js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, AlertJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(15 * 60 * 1000L)
                .setPersisted(true)
                .build());
    }

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Cheers and wins", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("When your partner logs a win, reacts or sends a message");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    static void show(Context c, int id, String title, String body) {
        channel(c);
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat).setColor(0xFFD9B879).setContentTitle(title).setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body)).setAutoCancel(true).setContentIntent(pi);
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }

    static String message(String coll, JSONObject d) {
        if ("reacts".equals(coll)) {
            String e = d.optString("e");
            return ("clap".equals(e) ? "👏" : "fire".equals(e) ? "🔥" : "❤️") + " Reacted to your update";
        }
        if ("msg".equals(d.optString("type"))) return (d.optString("reply").isEmpty() ? "" : "↩ ") + d.optString("text");
        switch (d.optString("kind")) {
            case "steps": return "Finished 10,000 steps 👟";
            case "squats": return "Finished 300 squats 💪";
            case "gym": return d.has("hrs") ? "Logged " + d.optString("hrs") + (d.optDouble("hrs") == 1 ? " hr" : " hrs") + " at the gym 🏋️" : "Went to the gym 🏋️";
            case "gym50": return "Hit 50 gym hours 🏋️";
            case "day": return "Finished a full day · +₹600 🎉";
            case "hat": return "Hit a hat-trick · +₹100 🔥";
            case "nyk": return "Won the Nykaa voucher 🎁";
            case "lvr": return "Won the Nykaa ₹10,000 squats voucher 🎁";
            case "phone": return "Won the iPhone challenge 📱";
            case "tier": return "Reached " + d.optInt("n") + " full days · ₹"
                    + NumberFormat.getInstance(new Locale("en", "IN")).format(d.optLong("amt")) + " bonus 🏆";
            default: return "New update on the cheer wall";
        }
    }

    /** Runs on a background thread. Shows alerts for new rows by the other person. */
    static void check(Context c) throws Exception {
        SharedPreferences p = prefs(c);
        String url = p.getString("url", ""), key = p.getString("key", ""), code = p.getString("code", ""), who = p.getString("who", "");
        if (url.isEmpty() || code.isEmpty() || who.isEmpty()) return;
        long last = p.getLong("last", 0);
        String q = url.replaceAll("/$", "") + "/rest/v1/kv?select=coll,id,data,at&coll=in.(feed,reacts)&order=at.asc&limit=50&at=gt." + last;
        HttpURLConnection h = (HttpURLConnection) new URL(q).openConnection();
        h.setConnectTimeout(15000); h.setReadTimeout(15000);
        h.setRequestProperty("apikey", key);
        h.setRequestProperty("Authorization", "Bearer " + key);
        h.setRequestProperty("x-ff-code", code);
        if (h.getResponseCode() != 200) return;
        InputStream in = h.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        JSONArray rows = new JSONArray(out.toString("UTF-8"));
        long max = last; int shown = 0;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject r = rows.getJSONObject(i);
            max = Math.max(max, r.optLong("at"));
            JSONObject d = r.optJSONObject("data");
            if (d == null || last == 0) continue;            // first run: start from now, no backlog
            String by = d.optString("by");
            if (by.isEmpty() || by.equals(who)) continue;     // only the other person's updates
            if (shown++ >= 5) continue;
            show(c, r.optString("coll").concat(r.optString("id")).hashCode(), by, message(r.optString("coll"), d));
        }
        if (last == 0 && max == 0) max = System.currentTimeMillis();
        p.edit().putLong("last", max).apply();
    }
}
