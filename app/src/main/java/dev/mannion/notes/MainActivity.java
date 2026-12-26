package dev.mannion.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int EXPORT_TEXT = 1;

    private static class Note {
        long id;
        String title;
        String body;
        long updated;
        Note(long id, String title, String body, long updated) {
            this.id = id; this.title = title; this.body = body; this.updated = updated;
        }
    }

    private final List<Note> notes = new ArrayList<>();
    private SharedPreferences prefs;
    private ListView listView;
    private ArrayAdapter<String> adapter;
    private Note editing;
    private EditText titleInput;
    private EditText bodyInput;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("notes", MODE_PRIVATE);
        load();
        showList();
    }

    private void load() {
        notes.clear();
        String raw = prefs.getString("data", "");
        if (raw.isEmpty()) return;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\\|", -1);
            if (p.length != 4) continue;
            try {
                notes.add(new Note(Long.parseLong(p[0]), decode(p[2]), decode(p[3]), Long.parseLong(p[1])));
            } catch (Exception ignored) {}
        }
        notes.sort((a, b) -> Long.compare(b.updated, a.updated));
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (Note n : notes) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(n.id).append('|').append(n.updated).append('|')
              .append(encode(n.title)).append('|').append(encode(n.body));
        }
        prefs.edit().putString("data", sb.toString()).apply();
    }

    private String encode(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }
    private String decode(String s) {
        return new String(Base64.decode(s, Base64.NO_WRAP), StandardCharsets.UTF_8);
    }

    private LinearLayout root() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(16), dp(16), dp(16), dp(16));
        layout.setBackgroundColor(Color.rgb(18, 18, 20));
        return layout;
    }

    private TextView heading(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(28);
        tv.setTextColor(Color.WHITE);
        tv.setPadding(0, 0, 0, dp(12));
        return tv;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        return b;
    }

    private void showList() {
        editing = null;
        LinearLayout layout = root();
        layout.addView(heading("Notes"));
        Button add = button("+ New note");
        add.setOnClickListener(v -> showEditor(null));
        layout.addView(add);
        Button export = button("Export notes as text");
        export.setEnabled(!notes.isEmpty());
        export.setOnClickListener(v -> chooseExportLocation());
        layout.addView(export);
        if (notes.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No notes yet. Tap New note to write one.");
            empty.setTextColor(Color.LTGRAY);
            empty.setTextSize(16);
            empty.setPadding(0, dp(24), 0, 0);
            layout.addView(empty);
        }
        listView = new ListView(this);
        List<String> labels = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault());
        for (Note n : notes) {
            String preview = n.body.replace('\n', ' ').trim();
            if (preview.length() > 60) preview = preview.substring(0, 60) + "...";
            labels.add(n.title + "\n" + fmt.format(new Date(n.updated)) + (preview.isEmpty() ? "" : "  " + preview));
        }
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(17);
                tv.setPadding(dp(8), dp(14), dp(8), dp(14));
                return tv;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, pos, id) -> showEditor(notes.get(pos)));
        listView.setOnItemLongClickListener((parent, view, pos, id) -> {
            confirmDelete(notes.get(pos));
            return true;
        });
        layout.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        TextView hint = new TextView(this);
        hint.setText("Long press a note to delete it. Notes stay on this phone, no account.");
        hint.setTextColor(Color.GRAY);
        hint.setGravity(Gravity.CENTER);
        layout.addView(hint);
        setContentView(layout);
    }

    private void chooseExportLocation() {
        Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE, "notes.txt");
        try {
            startActivityForResult(create, EXPORT_TEXT);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "No file picker is available", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != EXPORT_TEXT || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        try (OutputStream stream = getContentResolver().openOutputStream(data.getData(), "wt")) {
            if (stream == null) throw new IOException("No output available");
            try (Writer writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8)) {
                for (int i = 0; i < notes.size(); i++) {
                    if (i > 0) writer.write("\n\n--------------------\n\n");
                    Note note = notes.get(i);
                    writer.write(note.title);
                    writer.write("\n\n");
                    writer.write(note.body);
                }
                writer.write("\n");
            }
        } catch (IOException | SecurityException e) {
            Toast.makeText(this, "Could not export notes", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Notes exported", Toast.LENGTH_SHORT).show();
    }

    private void showEditor(Note note) {
        editing = note;
        LinearLayout layout = root();
        layout.addView(heading(note == null ? "New note" : "Edit note"));
        titleInput = new EditText(this);
        titleInput.setHint("Title");
        titleInput.setTextColor(Color.WHITE);
        titleInput.setHintTextColor(Color.GRAY);
        titleInput.setTextSize(20);
        titleInput.setSingleLine(true);
        if (note != null) titleInput.setText(note.title);
        layout.addView(titleInput);
        bodyInput = new EditText(this);
        bodyInput.setHint("Write your note...");
        bodyInput.setTextColor(Color.WHITE);
        bodyInput.setHintTextColor(Color.GRAY);
        bodyInput.setTextSize(17);
        bodyInput.setGravity(Gravity.TOP);
        if (note != null) bodyInput.setText(note.body);
        layout.addView(bodyInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button back = button("Back");
        back.setOnClickListener(v -> showList());
        Button saveBtn = button("Save");
        saveBtn.setOnClickListener(v -> saveNote());
        row.addView(back, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(saveBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (note != null) {
            Button del = button("Delete");
            del.setOnClickListener(v -> confirmDelete(note));
            row.addView(del, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        layout.addView(row);
        setContentView(layout);
        bodyInput.requestFocus();
    }

    private void saveNote() {
        String title = titleInput.getText().toString().trim();
        String body = bodyInput.getText().toString();
        if (title.isEmpty() && body.trim().isEmpty()) {
            Toast.makeText(this, "Note is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        if (title.isEmpty()) {
            String first = body.trim().split("\n")[0];
            title = first.length() > 40 ? first.substring(0, 40) : first;
        }
        long now = System.currentTimeMillis();
        if (editing == null) {
            notes.add(0, new Note(now, title, body, now));
        } else {
            editing.title = title;
            editing.body = body;
            editing.updated = now;
            notes.sort((a, b) -> Long.compare(b.updated, a.updated));
        }
        save();
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        showList();
    }

    private void confirmDelete(Note note) {
        new AlertDialog.Builder(this)
                .setTitle("Delete note?")
                .setMessage(note.title)
                .setPositiveButton("Delete", (d, w) -> {
                    notes.remove(note);
                    save();
                    showList();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override public void onBackPressed() {
        if (editing != null || titleInput != null && titleInput.getParent() != null) {
            // If editor is showing, go back to list instead of exiting.
            if (bodyInput != null && bodyInput.isShown()) { showList(); return; }
        }
        super.onBackPressed();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
