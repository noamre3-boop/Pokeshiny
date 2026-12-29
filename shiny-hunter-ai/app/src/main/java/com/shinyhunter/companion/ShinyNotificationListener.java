package com.shinyhunter.companion;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads Android notifications posted by the game; it never reads or controls game internals. */
public class ShinyNotificationListener extends NotificationListenerService {
    private static final String PREFS="shiny_hunter";
    private static final String HISTORY="history";
    private static final String ENABLED="monitor_enabled";
    private static final String SHINY_ONLY="shiny_only";
    private static final String SOUND="alert_sound";
    private static final String VIBRATE="alert_vibrate";
    private static final String COOLDOWN="alert_cooldown";
    private static final String CHANNEL="shiny_alerts";

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn==null) return;
        SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        if (!prefs.getBoolean(ENABLED,true)) return;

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
        if (combined.isEmpty()) return;

        boolean shiny=looksLikeShiny(combined);
        if (prefs.getBoolean(SHINY_ONLY,true) && !shiny) return;
        String species=shiny ? extractSpecies(title,body,big) : extractGeneric(title,body);
        if (!saveEvent(species,combined,pkg,shiny,prefs)) return;
        ShinyOverlayService.updateLatest(this,species,combined,shiny);
        showAlert(species,combined,shiny,prefs);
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
        return title.isEmpty() ? "Shiny detected" : title;
    }

    private String extractGeneric(String title,String body) {
        String value=title.trim();
        if (value.isEmpty()) value=body.trim();
        return value.isEmpty() ? "Pokémon notification" : value;
    }

    private boolean saveEvent(String species,String raw,String pkg,boolean shiny,SharedPreferences p) {
        try {
            JSONArray old=new JSONArray(p.getString(HISTORY,"[]"));
            long now=System.currentTimeMillis();
            int cooldown=Math.max(3,Math.min(60,p.getInt(COOLDOWN,8)));
            if (old.length()>0) {
                JSONObject last=old.optJSONObject(0);
                if (last!=null && species.equals(last.optString("species")) &&
                    shiny==last.optBoolean("shiny",true) && now-last.optLong("time")<cooldown*1000L) return false;
            }
            JSONArray next=new JSONArray();
            JSONObject item=new JSONObject();
            item.put("species",species); item.put("raw",raw); item.put("package",pkg);
            item.put("shiny",shiny); item.put("time",now);
            next.put(item);
            for(int i=0;i<old.length() && i<99;i++) next.put(old.get(i));
            p.edit().putString(HISTORY,next.toString()).apply();
            return true;
        } catch(Exception ignored) { return false; }
    }

    private void showAlert(String species,String raw,boolean shiny,SharedPreferences prefs) {
        NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null) return;
        boolean soundEnabled=prefs.getBoolean(SOUND,true);
        boolean vibrateEnabled=prefs.getBoolean(VIBRATE,true);
        String channelId=CHANNEL+"_s"+(soundEnabled ? "1" : "0")+"_v"+(vibrateEnabled ? "1" : "0");
        if(Build.VERSION.SDK_INT>=26 && nm.getNotificationChannel(channelId)==null) {
            String channelName="Shiny alerts" + (soundEnabled ? " • sound" : " • silent") + (vibrateEnabled ? " • vibration" : "");
            NotificationChannel channel=new NotificationChannel(channelId,channelName,NotificationManager.IMPORTANCE_HIGH);
            channel.enableVibration(vibrateEnabled);
            channel.setVibrationPattern(vibrateEnabled ? new long[]{0,250,150,250} : new long[]{0});
            Uri sound=soundEnabled ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) : null;
            channel.setSound(sound,new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build());
            nm.createNotificationChannel(channel);
        }
        Notification.Builder b=Build.VERSION.SDK_INT>=26 ? new Notification.Builder(this,channelId) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.star_big_on)
         .setContentTitle((shiny ? "✨ SHINY FOUND: " : "Pokémon: ")+species)
         .setContentText(raw.length()>120 ? raw.substring(0,117)+"..." : raw)
         .setAutoCancel(true);
        if (Build.VERSION.SDK_INT<26) {
            int defaults=0;
            if (soundEnabled) defaults|=Notification.DEFAULT_SOUND;
            if (vibrateEnabled) defaults|=Notification.DEFAULT_VIBRATE;
            b.setDefaults(defaults);
        }
        nm.notify((int)(System.currentTimeMillis() & 0x7fffffff),b.build());
    }
}
