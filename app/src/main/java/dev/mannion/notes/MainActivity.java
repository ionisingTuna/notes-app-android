package dev.mannion.notes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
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

import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    static class Note {
        long id;
        String title;
        String body;
        long created;
        long updated;
        boolean pinned;
        Note(long id, String title, String body, long created, long updated, boolean pinned) {
            this.id = id; this.title = title; this.body = body;
            this.created = created; this.updated = updated; this.pinned = pinned;
        }
    }

    private final List<Note> notes = new ArrayList<>();
    private final List<Note> visible = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private Note editing;
    private Note lastDeleted;
    private int lastDeletedIndex = -1;
    private EditText titleInput;
    private EditText bodyInput;
    private EditText searchInput;
    private String query = "";
    private boolean editorShowing = false;
    private Runnable autosaveTask;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("notes", MODE_PRIVATE);
        load();
        showList();
    }

    @Override protected void onPause() {
        super.onPause();
        if (editorShowing) autosave(false);
    }

    // Storage: one note per line, fields pipe separated, text Base64.
    // v1: id|updated|title|body   v2: id|updated|title|body|pinned|created
    private void load() {
        notes.clear();
        String raw = prefs.getString("data", "");
        if (raw.isEmpty()) return;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\\|", -1);
            if (p.length != 4 && p.length != 6) continue;
            try {
                long updated = Long.parseLong(p[1]);
                boolean pinned = p.length == 6 && "1".equals(p[4]);
                long created = p.length == 6 ? Long.parseLong(p[5]) : updated;
                notes.add(new Note(Long.parseLong(p[0]), decode(p[2]), decode(p[3]), created, updated, pinned));
            } catch (Exception ignored) {}
        }
        sortNotes();
    }

    private void save() {
        StringBuilder sb = new StringBuilder();
        for (Note n : notes) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(n.id).append('|').append(n.updated).append('|')
              .append(encode(n.title)).append('|').append(encode(n.body))
              .append('|').append(n.pinned ? 1 : 0).append('|').append(n.created);
        }
        prefs.edit().putString("data", sb.toString()).apply();
    }

    private void sortNotes() {
        notes.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(b.updated, a.updated);
        });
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
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Color.WHITE);
        tv.setPadding(0, 0, 0, dp(12));
        return tv;
    }

    private Button button(String text, String description) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setContentDescription(description);
        return b;
    }

    private EditText input(String hint, float size) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setContentDescription(hint);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.GRAY);
        et.setTextSize(size);
        et.setMinHeight(dp(48));
        return et;
    }

    private void showList() {
        editorShowing = false;
        editing = null;
        LinearLayout layout = root();
        layout.addView(heading("Notes"));

        searchInput = input("Search notes", 16);
        searchInput.setSingleLine(true);
        searchInput.setText(query);
        searchInput.setSelection(query.length());
        layout.addView(searchInput);

        Button add = button("+ New note", "Create a new note");
        add.setOnClickListener(v -> showEditor(null));
        layout.addView(add);

        visible.clear();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Note n : notes) {
            if (q.isEmpty() || n.title.toLowerCase(Locale.ROOT).contains(q)
                    || n.body.toLowerCase(Locale.ROOT).contains(q)) visible.add(n);
        }

        if (visible.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(notes.isEmpty()
                    ? "No notes yet.\nTap New note to write your first one."
                    : "No notes match \"" + query.trim() + "\".\nTry a different search.");
            empty.setTextColor(Color.LTGRAY);
            empty.setTextSize(16);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(40), 0, dp(40));
            layout.addView(empty);
        }

        ListView listView = new ListView(this);
        listView.setContentDescription("Your notes, pinned first, then most recently edited");
        List<String> labels = new ArrayList<>();
        SimpleDateFormat fmt = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        for (Note n : visible) {
            String preview = n.body.replace('\n', ' ').trim();
            if (preview.length() > 70) preview = preview.substring(0, 70) + "...";
            labels.add((n.pinned ? "📌 " : "") + n.title + "\n"
                    + fmt.format(new Date(n.updated))
                    + (preview.isEmpty() ? "" : "  " + preview));
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                TextView tv = (TextView) super.getView(pos, convert, parent);
                tv.setTextColor(Color.WHITE);
                tv.setTextSize(17);
                tv.setMinHeight(dp(56));
                tv.setPadding(dp(8), dp(14), dp(8), dp(14));
                tv.setContentDescription(visible.get(pos).title
                        + (visible.get(pos).pinned ? ", pinned" : "")
                        + ", edited " + fmt.format(new Date(visible.get(pos).updated)));
                return tv;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, pos, id) -> showEditor(visible.get(pos)));
        listView.setOnItemLongClickListener((parent, view, pos, id) -> {
            showNoteActions(visible.get(pos));
            return true;
        });
        layout.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (lastDeleted != null) {
            LinearLayout undoBar = new LinearLayout(this);
            undoBar.setOrientation(LinearLayout.HORIZONTAL);
            undoBar.setGravity(Gravity.CENTER_VERTICAL);
            TextView msg = new TextView(this);
            msg.setText("Deleted \"" + lastDeleted.title + "\"");
            msg.setTextColor(Color.WHITE);
            undoBar.addView(msg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button undo = button("Undo", "Undo delete");
            undo.setOnClickListener(v -> {
                notes.add(Math.min(Math.max(lastDeletedIndex, 0), notes.size()), lastDeleted);
                lastDeleted = null;
                sortNotes();
                save();
                showList();
            });
            undoBar.addView(undo);
            layout.addView(undoBar);
        }

        TextView hint = new TextView(this);
        hint.setText(notes.size() + (notes.size() == 1 ? " note" : " notes")
                + " on this phone. No account. Long press a note for pin, share, delete.");
        hint.setTextColor(Color.GRAY);
        hint.setGravity(Gravity.CENTER);
        layout.addView(hint);

        setContentView(layout);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String next = s.toString();
                if (!next.equals(query)) {
                    query = next;
                    handler.postDelayed(() -> {
                        if (!editorShowing && query.equals(next)) {
                            showList();
                            searchInput.requestFocus();
                        }
                    }, 250);
                }
            }
        });
    }

    private void showNoteActions(Note note) {
        String[] actions = {
            note.pinned ? "Unpin" : "Pin to top",
            "Share / export",
            "Delete"
        };
        new AlertDialog.Builder(this)
                .setTitle(note.title)
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        note.pinned = !note.pinned;
                        sortNotes();
                        save();
                        showList();
                    } else if (which == 1) {
                        shareNote(note);
                    } else {
                        deleteWithUndo(note);
                    }
                })
                .show();
    }

    private void deleteWithUndo(Note note) {
        lastDeletedIndex = notes.indexOf(note);
        lastDeleted = note;
        notes.remove(note);
        save();
        showList();
        handler.postDelayed(() -> {
            if (lastDeleted == note) {
                lastDeleted = null;
                if (!editorShowing) showList();
            }
        }, 8000);
    }

    private void shareNote(Note note) {
        String text = note.title + "\n\n" + note.body;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, note.title);
        intent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, "Share note"));
    }

    private void showEditor(Note note) {
        editorShowing = true;
        editing = note;
        LinearLayout layout = root();
        layout.addView(heading(note == null ? "New note" : "Edit note"));

        titleInput = input("Title", 20);
        titleInput.setSingleLine(true);
        if (note != null) titleInput.setText(note.title);
        layout.addView(titleInput);

        bodyInput = input("Write your note...", 17);
        bodyInput.setGravity(Gravity.TOP);
        if (note != null) bodyInput.setText(note.body);
        layout.addView(bodyInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView meta = new TextView(this);
        meta.setTextColor(Color.GRAY);
        meta.setTextSize(13);
        if (note != null) {
            SimpleDateFormat fmt = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
            meta.setText("Created " + fmt.format(new Date(note.created))
                    + "  ·  Edited " + fmt.format(new Date(note.updated))
                    + "  ·  " + wordCount(note.body) + " words. Autosaves as you type.");
        } else {
            meta.setText("Autosaves as you type.");
        }
        layout.addView(meta);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button back = button("Back", "Back to notes list");
        back.setOnClickListener(v -> { autosave(true); showList(); });
        row.addView(back, weight());
        if (note != null) {
            Button pin = button(note.pinned ? "Unpin" : "Pin", note.pinned ? "Unpin note" : "Pin note to top");
            pin.setOnClickListener(v -> {
                autosave(false);
                note.pinned = !note.pinned;
                sortNotes();
                save();
                showEditor(note);
            });
            row.addView(pin, weight());
            Button share = button("Share", "Share or export note");
            share.setOnClickListener(v -> { autosave(false); shareNote(note); });
            row.addView(share, weight());
            Button del = button("Delete", "Delete note");
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Delete note?")
                    .setMessage(note.title + "\nYou can undo for a few seconds.")
                    .setPositiveButton("Delete", (d, w) -> deleteWithUndo(note))
                    .setNegativeButton("Cancel", null)
                    .show());
            row.addView(del, weight());
        }
        layout.addView(row);
        setContentView(layout);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (autosaveTask != null) handler.removeCallbacks(autosaveTask);
                autosaveTask = () -> autosave(false);
                handler.postDelayed(autosaveTask, 600);
            }
        };
        titleInput.addTextChangedListener(watcher);
        bodyInput.addTextChangedListener(watcher);
        bodyInput.requestFocus();
        bodyInput.setSelection(bodyInput.getText().length());
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private int wordCount(String s) {
        String t = s.trim();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    /** Save current editor contents. Returns false if the note is empty. */
    private boolean autosave(boolean toastIfEmpty) {
        if (titleInput == null || bodyInput == null) return false;
        String title = titleInput.getText().toString().trim();
        String body = bodyInput.getText().toString();
        if (title.isEmpty() && body.trim().isEmpty()) {
            if (toastIfEmpty && editing == null) {
                Toast.makeText(this, "Empty note discarded", Toast.LENGTH_SHORT).show();
            }
            return false;
        }
        if (title.isEmpty()) {
            String first = body.trim().split("\n")[0];
            title = first.length() > 40 ? first.substring(0, 40) : first;
        }
        long now = System.currentTimeMillis();
        if (editing == null) {
            editing = new Note(now, title, body, now, now, false);
            notes.add(0, editing);
        } else {
            if (!title.equals(editing.title) || !body.equals(editing.body)) {
                editing.title = title;
                editing.body = body;
                editing.updated = now;
            }
        }
        sortNotes();
        save();
        return true;
    }

    @Override public void onBackPressed() {
        if (editorShowing) {
            autosave(true);
            showList();
            return;
        }
        super.onBackPressed();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
