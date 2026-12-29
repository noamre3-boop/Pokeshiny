package com.shinyhunter.companion;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads user-visible game notifications only; it does not inspect or control the game. */
public class ShinyNotificationListener extends NotificationListenerService {
    private static final String PREFS="shiny_hunter";
    private static final String HISTORY="history";
    private static final String ENABLED="monitor_enabled";
    private static final String CHANNEL="shiny_alerts";

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn==null || !getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean(ENABLED,true)) return;
        String pkg=sbn.getPackageName()==null ? "" : sbn.getPackageName().toLowerCase(Locale.ROOT);
        if (!(pkg.contains("pokemon") || pkg.contains("pgsharp") || pkg.contains("pokemongo"))) return;

        Notification n=sbn.getNotification();
        if (n==null || n.extras==null) return;
        CharSequence titleCs=n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs=n.extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence bigCs=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        String title=titleCs==null ? "" : titleCs.toString();
        String body=textCs==null ? "" : textCs.toString();
        String big=bigCs==null ? "" : bigCs.toString();
        String combined=(title+" "+body+" "+big).trim();
        if (combined.isEmpty() || !looksLikeShiny(combined)) return;

        String species=extractSpecies(title,body,big);
        if (!saveEvent(species,combined,pkg)) return;
        showAlert(species,combined);
    }

    static boolean looksLikeShiny(String text) {
        String s=text.toLowerCase(Locale.ROOT);
        return s.contains("shiny") || s.contains("✨") || s.contains("sparkle");
    }

    private String extractSpecies(String title,String body,String big) {
        String all=(title+" "+body+" "+big).replaceAll("\\s+"," ").trim();
        Matcher m=Pattern.compile("(?i)(?:shiny|✨)\\s*[:!–-]?\\s*([\\p{L}0-9' .-]{2,30}?)(?:\\s+(?:nearby|appeared|found|on the map)|[.!]|$)").matcher(all);
        if (m.find()) {
            String value=m.group(1).trim();
            if (!value.isEmpty() && !value.equalsIgnoreCase("pokemon")) return value;
        }
        return "Shiny detected";
    }

    private boolean saveEvent(String species,String raw,String pkg) {
        SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);
        try {
            JSONArray old=new JSONArray(p.getString(HISTORY,"[]"));
            long now=System.currentTimeMillis();
            if (old.length()>0) {
                JSONObject last=old.optJSONObject(old.length()-1);
                if (last!=null && species.equals(last.optString("species")) && now-last.optLong("time")<8000) return false;
            }
            JSONArray next=new JSONArray();
            JSONObject item=new JSONObject();
            item.put("species",species); item.put("raw",raw); item.put("package",pkg); item.put("time",now);
            next.put(item);
            for(int i=0;i<old.length() && i<99;i++) next.put(old.get(i));
            p.edit().putString(HISTORY,next.toString()).apply();
            return true;
        } catch(Exception ignored) { return false; }
    }

    private void showAlert(String species,String raw) {
        NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null) return;
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Shiny alerts",NotificationManager.IMPORTANCE_HIGH));
        Notification.Builder b=Build.VERSION.SDK_INT>=26 ? new Notification.Builder(this,CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.star_big_on)
         .setContentTitle("✨ SHINY FOUND: "+species)
         .setContentText(raw.length()>100 ? raw.substring(0,97)+"..." : raw)
         .setAutoCancel(true);
        nm.notify((int)(System.currentTimeMillis() & 0x7fffffff),b.build());
    }
}
