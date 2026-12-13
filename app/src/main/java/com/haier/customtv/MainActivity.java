package com.haier.customtv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private HomeView home;
    private SharedPreferences prefs;
    private Uri wallpaperUri;
    private static final int PICK_WALLPAPER = 41;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        prefs = getSharedPreferences("haier_home", MODE_PRIVATE);
        String saved = prefs.getString("wallpaper", null);
        if (saved != null) wallpaperUri = Uri.parse(saved);
        home = new HomeView();
        setContentView(home);
    }

    private void chooseWallpaper() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i, PICK_WALLPAPER); }
        catch (Exception e) { Toast.makeText(this, "Не удалось открыть выбор изображений", Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_WALLPAPER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                wallpaperUri = uri;
                prefs.edit().putString("wallpaper", uri.toString()).apply();
                home.loadWallpaper();
                home.invalidate();
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось сохранить обои", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showSettings() {
        String[] options = {"Выбрать обои", "Сбросить обои", "Формат времени: " + (prefs.getBoolean("24h", true) ? "24 часа" : "12 часов"), "О приложении"};
        new AlertDialog.Builder(this).setTitle("HAIER CUSTOM TV")
            .setItems(options, (d, which) -> {
                if (which == 0) chooseWallpaper();
                else if (which == 1) { wallpaperUri = null; prefs.edit().remove("wallpaper").apply(); home.loadWallpaper(); home.invalidate(); }
                else if (which == 2) { prefs.edit().putBoolean("24h", !prefs.getBoolean("24h", true)).apply(); home.invalidate(); }
                else new AlertDialog.Builder(this).setMessage("HAIER CUSTOM TV 1.0\nЛёгкий домашний экран для Android TV.").setPositiveButton("OK", null).show();
            }).show();
    }

    private void openApps() {
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<Intent> intents = new ArrayList<>();
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (android.content.pm.ResolveInfo ri : getPackageManager().queryIntentActivities(query, 0)) {
            if (ri.activityInfo.packageName.equals(getPackageName())) continue;
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            launch.setClassName(ri.activityInfo.packageName, ri.activityInfo.name);
            labels.add(ri.loadLabel(getPackageManager()).toString());
            intents.add(launch);
        }
        if (labels.isEmpty()) {
            Toast.makeText(this, "Приложения не найдены", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("Приложения")
            .setItems(labels.toArray(new String[0]), (d, which) -> {
                try { startActivity(intents.get(which)); } catch (Exception ignored) {}
            }).show();
    }

    private class HomeView extends View {
        private final Paint p = new Paint(3);
        private final RectF dock = new RectF();
        private Bitmap wallpaper;
        private int selected = 0;
        private final String[] dockLabels = {"Приложения", "Обои", "Настройки"};

        HomeView() { super(MainActivity.this); setFocusable(true); setFocusableInTouchMode(true); requestFocus(); loadWallpaper(); }
        void loadWallpaper() {
            wallpaper = null;
            if (wallpaperUri == null) return;
            try {
                BitmapFactory.Options bounds = new BitmapFactory.Options(); bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(getContentResolver().openInputStream(wallpaperUri), null, bounds);
                int sample = 1;
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1000) sample *= 2;
                BitmapFactory.Options opts = new BitmapFactory.Options(); opts.inSampleSize = sample;
                wallpaper = BitmapFactory.decodeStream(getContentResolver().openInputStream(wallpaperUri), null, opts);
            } catch (Exception ignored) { wallpaper = null; }
        }
        private void paintText(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
            p.setColor(color); p.setTextSize(size); p.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); p.setTextAlign(align); p.setShadowLayer(5, 1, 2, 0x88000000); c.drawText(s, x, y, p); p.clearShadowLayer();
        }
        private void rounded(Canvas c, RectF r, float radius, int color) { p.setColor(color); c.drawRoundRect(r, radius, radius, p); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w=getWidth(), h=getHeight();
            if (wallpaper != null) {
                float scale=Math.max(w/wallpaper.getWidth(), h/wallpaper.getHeight());
                float sw=wallpaper.getWidth()*scale, sh=wallpaper.getHeight()*scale;
                Rect src=new Rect(0,0,wallpaper.getWidth(),wallpaper.getHeight());
                RectF dst=new RectF((w-sw)/2,(h-sh)/2,(w+sw)/2,(h+sh)/2);
                p.setColor(Color.WHITE); c.drawBitmap(wallpaper,src,dst,p);
                p.setColor(0x33000000); c.drawRect(0,0,w,h,p);
            } else {
                p.setShader(new LinearGradient(0,0,w,h, new int[]{0xff183c4a,0xff557b78,0xff172d3a}, null, Shader.TileMode.CLAMP));
                c.drawRect(0,0,w,h,p); p.setShader(null);
                p.setColor(0x553b695f); c.drawCircle(w*.18f,h*.8f,h*.42f,p);
                p.setColor(0x554b756b); c.drawCircle(w*.82f,h*.9f,h*.48f,p);
                p.setColor(0x443b5c55); Path ridge=new Path(); ridge.moveTo(0,h*.72f); ridge.lineTo(w*.28f,h*.36f); ridge.lineTo(w*.53f,h*.72f); ridge.lineTo(w*.77f,h*.42f); ridge.lineTo(w,h*.72f); ridge.lineTo(w,h); ridge.lineTo(0,h); ridge.close(); c.drawPath(ridge,p);
            }
            paintText(c, new SimpleDateFormat(prefs.getBoolean("24h",true)?"HH:mm":"h:mm a",Locale.getDefault()).format(new Date()), w/2,h*.43f,Math.min(w*.105f,108),Color.WHITE,Paint.Align.CENTER);
            String date=new SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(new Date());
            paintText(c,date,w/2,h*.50f,Math.min(w*.027f,27),0xfff1f3f2,Paint.Align.CENTER);
            paintText(c,"Добро пожаловать домой",w/2,h*.57f,Math.min(w*.023f,22),0xffe5ece9,Paint.Align.CENTER);
            for(int i=0;i<3;i++){
                float x=w-58-i*58, y=48;
                p.setColor(0x55ffffff); c.drawCircle(x,y,18,p);
                paintText(c,new String[]{"◐","♡","⚙"}[i],x,y+7,20,Color.WHITE,Paint.Align.CENTER);
            }
            dock.set(w*.30f,h*.82f,w*.70f,h*.96f);
            rounded(c,dock,28,0x775c686b);
            float cell=dock.width()/3;
            for(int i=0;i<3;i++){
                float x=dock.left+cell*(i+.5f);
                if(i==selected){ p.setColor(0x44ffffff); c.drawRoundRect(x-cell*.42f,dock.top+8,x+cell*.42f,dock.bottom-8,18,18,p); }
                paintText(c,new String[]{"▦","▧","⚙"}[i],x,dock.top+43,27,Color.WHITE,Paint.Align.CENTER);
                paintText(c,dockLabels[i],x,dock.top+68,Math.min(w*.016f,16),Color.WHITE,Paint.Align.CENTER);
            }
        }
        private void activate() { if(selected==0) openApps(); else if(selected==1) chooseWallpaper(); else showSettings(); }
        @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
            if(keyCode==KeyEvent.KEYCODE_DPAD_LEFT){ selected=(selected+2)%3; invalidate(); return true; }
            if(keyCode==KeyEvent.KEYCODE_DPAD_RIGHT){ selected=(selected+1)%3; invalidate(); return true; }
            if(keyCode==KeyEvent.KEYCODE_DPAD_CENTER || keyCode==KeyEvent.KEYCODE_ENTER){ activate(); return true; }
            if(keyCode==KeyEvent.KEYCODE_MENU){ showSettings(); return true; }
            return super.onKeyDown(keyCode,event);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if(e.getAction()==MotionEvent.ACTION_UP){
                float cell=dock.width()/3;
                if(dock.contains(e.getX(),e.getY())){
                    selected=Math.max(0,Math.min(2,(int)((e.getX()-dock.left)/cell))); activate(); invalidate(); return true;
                }
                if(e.getY()<100 && e.getX()>getWidth()-220){ showSettings(); return true; }
            }
            return true;
        }
    }
}
