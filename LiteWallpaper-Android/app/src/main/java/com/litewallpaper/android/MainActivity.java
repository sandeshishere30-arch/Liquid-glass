package com.litewallpaper.android;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.LinkedHashSet;
import java.util.Set;

/** LiteWallpaper Android library and live-wallpaper controls. */
public class MainActivity extends Activity {
    private static final int PICK_MEDIA = 41;
    private static final String PREFS = "wallpaper";
    private static final String LIBRARY = "library";
    private TextView selectedLabel;
    private LinearLayout libraryList;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildScreen();
        refreshScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 34, 24, 28);
        root.setBackgroundColor(0xff101318);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("LiteWallpaper"); title.setTextSize(29); title.setTextColor(0xffffffff);
        root.addView(title);
        TextView subtitle = new TextView(this);
        subtitle.setText("Your wallpaper library"); subtitle.setTextSize(15);
        subtitle.setTextColor(0xffaeb8c8); subtitle.setPadding(0, 5, 0, 20);
        root.addView(subtitle);

        selectedLabel = new TextView(this);
        selectedLabel.setTextColor(0xffe7ebf2); selectedLabel.setTextSize(14);
        selectedLabel.setPadding(0, 12, 0, 16); root.addView(selectedLabel);

        Button add = button("＋  Add image, GIF or video");
        add.setOnClickListener(v -> chooseMedia()); root.addView(add, match());

        TextView heading = sectionTitle("WALLPAPER LIBRARY");
        root.addView(heading);
        libraryList = new LinearLayout(this);
        libraryList.setOrientation(LinearLayout.VERTICAL);
        root.addView(libraryList);

        TextView settings = sectionTitle("PLAYBACK SETTINGS"); root.addView(settings);
        Switch crop = new Switch(this); crop.setText("Fill screen (crop edges)"); styleSwitch(crop);
        crop.setChecked(prefs().getBoolean("crop", true));
        crop.setOnCheckedChangeListener((b, checked) -> prefs().edit().putBoolean("crop", checked).apply());
        root.addView(crop, match());

        Switch sound = new Switch(this); sound.setText("Enable video wallpaper sound"); styleSwitch(sound);
        sound.setChecked(prefs().getBoolean("sound", false));
        sound.setOnCheckedChangeListener((b, checked) -> prefs().edit().putBoolean("sound", checked).apply());
        root.addView(sound, match());

        Switch rotate = new Switch(this); rotate.setText("Rotate wallpapers automatically (30 sec)"); styleSwitch(rotate);
        rotate.setChecked(prefs().getBoolean("rotate", false));
        rotate.setOnCheckedChangeListener((b, checked) -> prefs().edit().putBoolean("rotate", checked).apply());
        root.addView(rotate, match());

        Button apply = button("Preview / set live wallpaper");
        apply.setOnClickListener(v -> openWallpaperPreview());
        LinearLayout.LayoutParams ap = match(); ap.topMargin = 20; root.addView(apply, ap);

        TextView note = new TextView(this);
        note.setText("Tip: tap an item in your library to make it the active wallpaper. Android will show its system preview before applying it.");
        note.setTextColor(0xff929eae); note.setTextSize(12); note.setPadding(2, 20, 2, 0);
        root.addView(note);
        setContentView(scroll);
    }

    private android.content.SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }
    private LinearLayout.LayoutParams match() { return new LinearLayout.LayoutParams(-1, -2); }
    private Button button(String label) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); return b;
    }
    private TextView sectionTitle(String text) {
        TextView t = new TextView(this); t.setText(text); t.setTextColor(0xff7f9fc7);
        t.setTextSize(11); t.setLetterSpacing(.12f); t.setPadding(0, 25, 0, 8); return t;
    }
    private void styleSwitch(Switch s) { s.setTextColor(0xffe5e9f0); s.setTextSize(14); s.setPadding(0, 8, 0, 8); }

    private void chooseMedia() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE); intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, PICK_MEDIA);
    }

    private ArrayList<String> getLibrary() {
        ArrayList<String> result = new ArrayList<>();
        String json = prefs().getString("library_ordered", null);
        if (json != null) {
            try {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    String item = array.optString(i, null);
                    if (item != null && !result.contains(item)) result.add(item);
                }
                return result;
            } catch (JSONException ignored) { }
        }
        Set<String> legacy = prefs().getStringSet(LIBRARY, Collections.<String>emptySet());
        result.addAll(legacy);
        saveLibrary(result);
        return result;
    }
    private void saveLibrary(ArrayList<String> values) {
        JSONArray array = new JSONArray();
        for (String value : values) array.put(value);
        prefs().edit().putString("library_ordered", array.toString())
                .putStringSet(LIBRARY, new LinkedHashSet<>(values)).apply();
    }
    private void activate(String value) {
        prefs().edit().putString("uri", value).apply(); refreshScreen();
        Toast.makeText(this, "Active wallpaper changed", Toast.LENGTH_SHORT).show();
    }
    private void refreshScreen() {
        String active = prefs().getString("uri", null);
        selectedLabel.setText(active == null ? "No active wallpaper selected" : "Active wallpaper: " + displayName(Uri.parse(active)));
        libraryList.removeAllViews();
        ArrayList<String> items = getLibrary();
        if (items.isEmpty()) {
            TextView empty = new TextView(this); empty.setText("Your library is empty. Add media from your phone.");
            empty.setTextColor(0xff9da6b5); empty.setPadding(0, 8, 0, 12); libraryList.addView(empty);
        }
        for (String item : items) {
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, 3, 0, 3);
            TextView name = new TextView(this); name.setText(displayName(Uri.parse(item)));
            name.setTextColor(item.equals(active) ? 0xff9fd3ff : 0xffe1e6ee); name.setTextSize(14);
            name.setMaxLines(2); name.setOnClickListener(v -> activate(item));
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            Button remove = new Button(this); remove.setText("Remove"); remove.setAllCaps(false);
            remove.setOnClickListener(v -> {
                ArrayList<String> updated = getLibrary(); updated.remove(item); saveLibrary(updated);
                if (item.equals(prefs().getString("uri", null))) prefs().edit().remove("uri").apply();
                refreshScreen();
            });
            row.addView(remove); libraryList.addView(row);
        }
    }
    private String displayName(Uri uri) {
        String last = uri.getLastPathSegment();
        if (last == null || last.trim().isEmpty()) return "Selected media";
        int slash = last.lastIndexOf('/'); return last.substring(slash + 1);
    }
    private void openWallpaperPreview() {
        if (prefs().getString("uri", null) == null) {
            Toast.makeText(this, "Choose media from your library first.", Toast.LENGTH_SHORT).show(); return;
        }
        Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
        intent.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                new ComponentName(this, WallpaperServiceImpl.class));
        startActivity(intent);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_MEDIA && result == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException ignored) { }
            ArrayList<String> items = getLibrary();
            if (!items.contains(uri.toString())) items.add(uri.toString());
            saveLibrary(items); activate(uri.toString());
            Toast.makeText(this, "Added to your wallpaper library.", Toast.LENGTH_SHORT).show();
        }
    }
}
