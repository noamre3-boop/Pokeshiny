package com.shinyhunter.companion;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.content.Intent;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.content.SharedPreferences;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "shiny_hunter";
    private static final String HISTORY = "history";
    private static final String ENABLED = "monitor_enabled";
    private TextView status, count;
    private LinearLayout historyBox;
    private Switch monitorSwitch;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(9,11,16));
        getWindow().setNavigationBarColor(Color.rgb(9,11,16));
        buildUi();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 42);
        }
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(28),dp(20),dp(24));
        root.setBackgroundColor(Color.rgb(9,11,16));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(text("✦  SHINY HUNTER AI",25,Color.WHITE,true));
        TextView sub = text("POKÉMON GO COMPANION  •  ANDROID",11,0xFF9CA3AF,true);
        sub.setPadding(0,dp(6),0,dp(24)); root.addView(sub);

        LinearLayout panel = card(); root.addView(panel);
        status = text("MONITOR NOT CONNECTED",13,0xFFFBBF24,true); panel.addView(status);
        TextView desc = text("Reads visible PGSharp notifications and alerts only when the message indicates a Shiny.",14,0xFFD1D5DB,false);
        desc.setPadding(0,dp(10),0,dp(12)); panel.addView(desc);

        monitorSwitch = new Switch(this);
        monitorSwitch.setText("Enable Shiny monitoring");
        monitorSwitch.setTextColor(Color.WHITE);
        monitorSwitch.setTextSize(15);
        panel.addView(monitorSwitch);
        monitorSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs().edit().putBoolean(ENABLED,checked).apply();
            refresh();
        });

        Button access = button("GRANT NOTIFICATION ACCESS"); root.addView(access);
        access.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

        Button test = button("SEND TEST SHINY ALERT"); root.addView(test);
        test.setOnClickListener(v -> sendTestAlert());

        TextView h = text("HUNT HISTORY",17,Color.WHITE,true);
        h.setPadding(0,dp(26),0,dp(10)); root.addView(h);
        count = text("0 shiny alerts",12,0xFF9CA3AF,false); root.addView(count);
        historyBox = new LinearLayout(this);
        historyBox.setOrientation(LinearLayout.VERTICAL);
        historyBox.setPadding(0,dp(10),0,0);
        root.addView(historyBox);

        Button clear = button("CLEAR HISTORY"); root.addView(clear);
        clear.setOnClickListener(v -> { prefs().edit().remove(HISTORY).apply(); refresh(); });

        TextView foot = text("Privacy: notifications are processed locally and stored on this device. No account login, game modification, screen scraping, or automatic catching.",11,0xFF6B7280,false);
        foot.setPadding(0,dp(20),0,0); root.addView(foot);
    }

    private void refresh() {
        if (monitorSwitch == null) return;
        boolean enabled = prefs().getBoolean(ENABLED,true);
        monitorSwitch.setOnCheckedChangeListener(null);
        monitorSwitch.setChecked(enabled);
        monitorSwitch.setOnCheckedChangeListener((v,checked) -> {
            prefs().edit().putBoolean(ENABLED,checked).apply();
            refresh();
        });

        boolean access = isNotificationAccessGranted();
        status.setText(access ? (enabled ? "● MONITOR READY" : "● MONITOR PAUSED") : "● NOTIFICATION ACCESS REQUIRED");
        status.setTextColor(access ? 0xFF86EFAC : 0xFFFBBF24);
        historyBox.removeAllViews();
        try {
            JSONArray arr = new JSONArray(prefs().getString(HISTORY,"[]"));
            count.setText(arr.length() + (arr.length()==1 ? " shiny alert" : " shiny alerts"));
            if (arr.length()==0) historyBox.addView(text("No Shiny notifications yet. Enable PGSharp Shiny notifications first.",13,0xFF9CA3AF,false));
            for (int i=0;i<arr.length();i++) {
                JSONObject item = arr.getJSONObject(i);
                String species = item.optString("species","Shiny detected");
                String when = new SimpleDateFormat("dd/MM  HH:mm:ss",Locale.getDefault()).format(new Date(item.optLong("time")));
                LinearLayout row = card();
                row.setPadding(dp(14),dp(12),dp(14),dp(12));
                row.addView(text("✨  "+species,16,Color.WHITE,true));
                row.addView(text(when,11,0xFF9CA3AF,false));
                historyBox.addView(row);
            }
        } catch (Exception e) { count.setText("History unavailable"); }
    }

    private void sendTestAlert() {
        NotificationManager nm = (NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if (nm==null) return;
        String channel="shiny_alerts";
        if (Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel(channel,"Shiny alerts",NotificationManager.IMPORTANCE_HIGH));
        Notification.Builder b = Build.VERSION.SDK_INT>=26 ? new Notification.Builder(this,channel) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.star_big_on)
         .setContentTitle("✨ SHINY FOUND: Pikachu (TEST)")
         .setContentText("Local test alert — no game interaction.")
         .setAutoCancel(true);
        nm.notify(42001,b.build());
        new AlertDialog.Builder(this).setTitle("Test alert sent")
            .setMessage("Check your notification shade. This is only a local test.")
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
