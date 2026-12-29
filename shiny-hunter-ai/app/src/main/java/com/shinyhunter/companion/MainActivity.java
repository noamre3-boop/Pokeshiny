package com.shinyhunter.companion;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "shiny_hunter";
    private static final String HISTORY = "history";
    private static final String ENABLED = "monitor_enabled";
    private static final String OVERLAY = "overlay_enabled";
    private static final String SHINY_ONLY = "shiny_only";
    private static final String SOUND = "alert_sound";
    private static final String VIBRATE = "alert_vibrate";
    private static final String COOLDOWN = "alert_cooldown";
    private static final String GAME_PACKAGE = "com.nianticlabs.pokemongo";

    private TextView status, count, cooldownLabel;
    private LinearLayout historyBox;
    private Switch monitorSwitch, overlaySwitch, shinyOnlySwitch, soundSwitch, vibrateSwitch;
    private boolean pendingOpenGame;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(9,11,16));
        getWindow().setNavigationBarColor(Color.rgb(9,11,16));
        buildUi();
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 42);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 71 && pendingOpenGame) {
            pendingOpenGame = false;
            if (canDrawOverlay()) {
                startOverlayAndGame();
            } else {
                Toast.makeText(this, "Overlay permission was not granted.", Toast.LENGTH_LONG).show();
                refresh();
            }
        } else {
            refresh();
        }
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(28),dp(20),dp(24));
        root.setBackgroundColor(Color.rgb(9,11,16));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text("✦  SHINY HUNTER AI",25,Color.WHITE,true));
        TextView sub = text("FLOATING COMPANION  •  POKÉMON GO / PGSHARP",11,0xFF9CA3AF,true);
        sub.setPadding(0,dp(6),0,dp(24)); root.addView(sub);

        LinearLayout panel = card(); root.addView(panel);
        status = text("CHECKING PERMISSIONS…",13,0xFFFBBF24,true); panel.addView(status);
        TextView desc = text("A small draggable panel can stay above the game. It reads only notifications that Pokémon GO / PGSharp posts to Android.",14,0xFFD1D5DB,false);
        desc.setPadding(0,dp(10),0,dp(12)); panel.addView(desc);

        Button open = button("OPEN PGSHARP + FLOATING PANEL"); root.addView(open);
        open.setOnClickListener(v -> requestOverlayThenOpenGame());

        overlaySwitch = makeSwitch("Show floating panel", OVERLAY, false);
        root.addView(overlaySwitch);
        monitorSwitch = makeSwitch("Enable notification monitoring", ENABLED, true);
        root.addView(monitorSwitch);
        shinyOnlySwitch = makeSwitch("Shiny Only filter", SHINY_ONLY, true);
        root.addView(shinyOnlySwitch);
        soundSwitch = makeSwitch("Sound on detection", SOUND, true);
        root.addView(soundSwitch);
        vibrateSwitch = makeSwitch("Vibrate on detection", VIBRATE, true);
        root.addView(vibrateSwitch);

        LinearLayout cooldownCard = card(); root.addView(cooldownCard);
        cooldownLabel = text("",14,Color.WHITE,true); cooldownCard.addView(cooldownLabel);
        SeekBar cooldown = new SeekBar(this);
        cooldown.setMax(57);
        cooldown.setProgress(Math.max(0, Math.min(57, prefs().getInt(COOLDOWN,8)-3)));
        cooldownCard.addView(cooldown);
        cooldown.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser) {
                int seconds = progress + 3;
                cooldownLabel.setText("Duplicate alert cooldown: " + seconds + " seconds");
                if (fromUser) prefs().edit().putInt(COOLDOWN,seconds).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        cooldownLabel.setText("Duplicate alert cooldown: " + (cooldown.getProgress()+3) + " seconds");

        Button access = button("GRANT NOTIFICATION ACCESS"); root.addView(access);
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        Button overlayPermission = button("GRANT FLOATING WINDOW PERMISSION"); root.addView(overlayPermission);
        overlayPermission.setOnClickListener(v -> openOverlayPermissionSettings());

        Button test = button("SEND TEST SHINY ALERT"); root.addView(test);
        test.setOnClickListener(v -> sendTestAlert());

        TextView h = text("HUNT HISTORY",17,Color.WHITE,true);
        h.setPadding(0,dp(26),0,dp(10)); root.addView(h);
        count = text("0 alerts",12,0xFF9CA3AF,false); root.addView(count);
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        historyBox.setPadding(0,dp(10),0,0);
        root.addView(historyBox);

        Button clear = button("CLEAR HISTORY"); root.addView(clear);
        clear.setOnClickListener(v -> { prefs().edit().remove(HISTORY).apply(); refresh(); });

        TextView foot = text("Detection limit: the overlay can show a Pokémon's name or location only when PGSharp includes that information in a notification. It cannot scan the game screen, inspect game data, or guarantee every Shiny encounter.",11,0xFF6B7280,false);
        foot.setPadding(0,dp(20),0,0); root.addView(foot);
    }

    private Switch makeSwitch(String label, String key, boolean defaultValue) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(Color.WHITE);
        s.setTextSize(15);
        s.setPadding(dp(4),dp(8),dp(4),dp(8));
        s.setChecked(prefs().getBoolean(key,defaultValue));
        s.setOnCheckedChangeListener((v,checked) -> {
            prefs().edit().putBoolean(key,checked).apply();
            if (OVERLAY.equals(key)) {
                if (checked) {
                    if (canDrawOverlay()) startOverlay();
                    else {
                        s.setChecked(false);
                        pendingOpenGame = false;
                        openOverlayPermissionSettings();
                    }
                } else {
                    stopService(new Intent(this,ShinyOverlayService.class));
                }
            }
            refresh();
        });
        return s;
    }

    private void requestOverlayThenOpenGame() {
        if (canDrawOverlay()) {
            startOverlayAndGame();
        } else {
            pendingOpenGame = true;
            openOverlayPermissionSettings();
        }
    }

    private void openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= 23) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent,71);
        }
    }

    private boolean canDrawOverlay() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private void startOverlayAndGame() {
        prefs().edit().putBoolean(OVERLAY,true).apply();
        startOverlay();
        Intent launch = findGameLauncher();
        if (launch == null) {
            new AlertDialog.Builder(this)
                .setTitle("Pokémon GO / PGSharp not found")
                .setMessage("Install or open your PGSharp build once. This launcher looks for the standard Pokémon GO Android package (com.nianticlabs.pokemongo). The floating panel can still be started manually.")
                .setPositiveButton("OK",null).show();
            refresh();
            return;
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(launch);
        refresh();
    }

    private Intent findGameLauncher() {
        Intent known = getPackageManager().getLaunchIntentForPackage(GAME_PACKAGE);
        if (known != null) return known;
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : getPackageManager().queryIntentActivities(query,0)) {
            String label = info.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT);
            if (label.contains("pgsharp") || label.contains("pokemon go") || label.contains("pokémon go")) {
                Intent launch = new Intent(Intent.ACTION_MAIN);
                launch.addCategory(Intent.CATEGORY_LAUNCHER);
                launch.setClassName(info.activityInfo.packageName,info.activityInfo.name);
                return launch;
            }
        }
        return null;
    }

    private void startOverlay() {
        if (!canDrawOverlay()) return;
        try {
            startService(new Intent(this,ShinyOverlayService.class));
            prefs().edit().putBoolean(OVERLAY,true).apply();
        } catch (Exception e) {
            Toast.makeText(this,"Could not start floating panel: " + e.getMessage(),Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private void refresh() {
        if (status == null) return;
        boolean notificationAccess = isNotificationAccessGranted();
        boolean overlayAccess = canDrawOverlay();
        boolean monitoring = prefs().getBoolean(ENABLED,true);
        boolean overlayOn = prefs().getBoolean(OVERLAY,false);
        status.setText((notificationAccess ? "● NOTIFICATION ACCESS ON" : "● NOTIFICATION ACCESS NEEDED") +
            "   •   " + (overlayAccess ? "OVERLAY READY" : "OVERLAY PERMISSION NEEDED") +
            "   •   " + (monitoring ? "MONITOR ON" : "MONITOR PAUSED"));
        status.setTextColor(notificationAccess && overlayAccess ? 0xFF86EFAC : 0xFFFBBF24);
        syncSwitch(overlaySwitch,overlayOn);
        syncSwitch(monitorSwitch,monitoring);
        syncSwitch(shinyOnlySwitch,prefs().getBoolean(SHINY_ONLY,true));
        syncSwitch(soundSwitch,prefs().getBoolean(SOUND,true));
        syncSwitch(vibrateSwitch,prefs().getBoolean(VIBRATE,true));

        if (historyBox == null) return;
        historyBox.removeAllViews();
        try {
            JSONArray arr = new JSONArray(prefs().getString(HISTORY,"[]"));
            count.setText(arr.length() + (arr.length()==1 ? " alert" : " alerts"));
            if (arr.length()==0) historyBox.addView(text("No detections yet. Enable Shiny notifications in PGSharp.",13,0xFF9CA3AF,false));
            for (int i=0;i<arr.length() && i<12;i++) {
                JSONObject item = arr.getJSONObject(i);
                String species = item.optString("species","Pokémon detected");
                boolean shiny = item.optBoolean("shiny",true);
                String when = new SimpleDateFormat("dd/MM  HH:mm:ss",Locale.getDefault()).format(new Date(item.optLong("time")));
                LinearLayout row = card();
                row.setPadding(dp(14),dp(12),dp(14),dp(12));
                row.addView(text((shiny ? "✨  " : "◉  ")+species,15,Color.WHITE,true));
                row.addView(text(when,11,0xFF9CA3AF,false));
                String detail = item.optString("raw","");
                if (!detail.isEmpty()) row.addView(text(detail,11,0xFF9CA3AF,false));
                historyBox.addView(row);
            }
        } catch (Exception e) { count.setText("History unavailable"); }
    }

    private void syncSwitch(Switch s,boolean value) {
        if (s == null || s.isChecked() == value) return;
        s.setOnCheckedChangeListener(null);
        s.setChecked(value);
        s.setOnCheckedChangeListener((v,checked) -> {
            String key = s == overlaySwitch ? OVERLAY :
                s == monitorSwitch ? ENABLED :
                s == shinyOnlySwitch ? SHINY_ONLY :
                s == soundSwitch ? SOUND : VIBRATE;
            prefs().edit().putBoolean(key,checked).apply();
            if (OVERLAY.equals(key)) {
                if (checked && canDrawOverlay()) startOverlay();
                else if (!checked) stopService(new Intent(this,ShinyOverlayService.class));
                else { s.setChecked(false); openOverlayPermissionSettings(); }
            }
            refresh();
        });
    }

    private void sendTestAlert() {
        NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if (nm==null) return;
        String channel="shiny_alerts";
        if (Build.VERSION.SDK_INT>=26 && nm.getNotificationChannel(channel)==null) {
            NotificationChannel c = new NotificationChannel(channel,"Shiny alerts",NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(c);
        }
        Notification.Builder b = Build.VERSION.SDK_INT>=26 ? new Notification.Builder(this,channel) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.star_big_on)
         .setContentTitle("✨ SHINY FOUND: Pikachu (TEST)")
         .setContentText("Local test alert — no game interaction.")
         .setAutoCancel(true);
        nm.notify(42001,b.build());
        ShinyOverlayService.updateLatest(this,"Pikachu (TEST)","Local test alert — no game interaction.",true);
        new AlertDialog.Builder(this).setTitle("Test alert sent")
            .setMessage("Check the notification shade and, if enabled, the floating panel.")
            .setPositiveButton("OK",null).show();
    }

    private boolean isNotificationAccessGranted() {
        String enabled = Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        return enabled!=null && enabled.contains(getPackageName());
    }
    private SharedPreferences prefs() { return getSharedPreferences(PREFS,MODE_PRIVATE); }
    private LinearLayout card() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16),dp(16),dp(16),dp(16)); l.setBackgroundColor(0xFF171B24);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(12); l.setLayoutParams(p);
        return l;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private Button button(String s) {
        Button b=new Button(this); b.setText(s); b.setTextColor(0xFF111827); b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFA3E635));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(10); b.setLayoutParams(p);
        return b;
    }
    private int dp(int x) { return (int)(x*getResources().getDisplayMetrics().density+0.5f); }
}
