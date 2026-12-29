package com.shinyhunter.companion;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class ShinyOverlayService extends Service {
    private static ShinyOverlayService instance;
    private WindowManager windowManager;
    private WindowManager.LayoutParams params;
    private LinearLayout panel, body;
    private TextView latestView, statusView, collapseButton;
    private boolean expanded = true;
    private final Handler main = new Handler(Looper.getMainLooper());
    private float startX, startY;
    private int initialX, initialY;

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        windowManager = (WindowManager)getSystemService(WINDOW_SERVICE);
    }

    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this,"Allow display over other apps first.",Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (panel == null) createPanel();
        return START_STICKY;
    }

    private void createPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12),dp(10),dp(12),dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF0181D27);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1),0xFF84CC16);
        panel.setBackground(bg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("✦ SHINY HUNTER",14,Color.WHITE,true);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        collapseButton = label("—",20,0xFFA3E635,true);
        header.addView(collapseButton);
        TextView close = label("  ×",22,0xFF9CA3AF,true);
        header.addView(close);
        panel.addView(header);

        title.setOnTouchListener((v,event) -> drag(event));
        collapseButton.setOnClickListener(v -> toggleExpanded());
        close.setOnClickListener(v -> stopSelf());

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0,dp(8),0,0);
        panel.addView(body);

        statusView = label("● SHINY ONLY  •  MONITORING",10,0xFFA3E635,true);
        body.addView(statusView);
        latestView = label("Waiting for a Shiny notification…",13,0xFFE5E7EB,false);
        latestView.setPadding(0,dp(8),0,dp(6));
        latestView.setMaxWidth(dp(250));
        body.addView(latestView);

        Button settings = miniButton("SETTINGS");
        body.addView(settings);
        settings.setOnClickListener(v -> {
            Intent i = new Intent(this,MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
        });

        params = new WindowManager.LayoutParams(
            dp(270),WindowManager.LayoutParams.WRAP_CONTENT,
            Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = dp(12);
        params.y = dp(130);
        try {
            windowManager.addView(panel,params);
            android.content.SharedPreferences p=getSharedPreferences("shiny_hunter",MODE_PRIVATE);
            String oldName=p.getString("latest_species","");
            String oldText=p.getString("latest_raw","");
            boolean oldShiny=p.getBoolean("latest_shiny",true);
            if (!oldName.isEmpty()) updatePanel(oldName,oldText,oldShiny);
        } catch (Exception e) {
            panel = null;
            Toast.makeText(this,"Could not display the floating panel.",Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    private boolean drag(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                initialX=params.x; initialY=params.y;
                startX=event.getRawX(); startY=event.getRawY();
                return true;
            case MotionEvent.ACTION_MOVE:
                params.x=initialX+(int)(startX-event.getRawX());
                params.y=initialY+(int)(event.getRawY()-startY);
                try { windowManager.updateViewLayout(panel,params); } catch (Exception ignored) {}
                return true;
            default:
                return true;
        }
    }

    private void toggleExpanded() {
        expanded=!expanded;
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        collapseButton.setText(expanded ? "—" : "+");
        params.width=expanded ? dp(270) : dp(190);
        try { windowManager.updateViewLayout(panel,params); } catch (Exception ignored) {}
    }

    private void updatePanel(String species,String raw,boolean shiny) {
        if (latestView==null) return;
        statusView.setText(shiny ? "● SHINY ONLY  •  DETECTED" : "● POKÉMON NOTIFICATION");
        latestView.setText((shiny ? "✨ " : "◉ ") + species + (raw==null || raw.isEmpty() ? "" : "\n"+raw));
    }

    public static void updateLatest(Context context,String species,String raw,boolean shiny) {
        context.getSharedPreferences("shiny_hunter",MODE_PRIVATE).edit()
            .putString("latest_species",species)
            .putString("latest_raw",raw)
            .putBoolean("latest_shiny",shiny).apply();
        ShinyOverlayService current=instance;
        if (current!=null) current.main.post(() -> current.updatePanel(species,raw,shiny));
    }

    private TextView label(String text,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }

    private Button miniButton(String text) {
        Button b=new Button(this);
        b.setText(text); b.setTextSize(10); b.setTextColor(0xFF111827);
        b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        b.setPadding(dp(8),0,dp(8),0);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFA3E635));
        return b;
    }

    private int dp(int x) { return (int)(x*getResources().getDisplayMetrics().density+0.5f); }

    @Override public void onDestroy() {
        if (panel!=null && windowManager!=null) {
            try { windowManager.removeView(panel); } catch (Exception ignored) {}
        }
        panel=null;
        getSharedPreferences("shiny_hunter",MODE_PRIVATE).edit().putBoolean("overlay_enabled",false).apply();
        instance=null;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
