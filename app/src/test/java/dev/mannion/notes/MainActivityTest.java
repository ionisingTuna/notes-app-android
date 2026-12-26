package dev.mannion.notes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowToast;

import java.util.function.Predicate;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MainActivityTest {
    private SharedPreferences prefs;
    private ActivityController<MainActivity> activity;

    @Before public void clearNotes() {
        prefs = RuntimeEnvironment.getApplication()
                .getSharedPreferences("notes", Context.MODE_PRIVATE);
        prefs.edit().clear().commit();
    }

    @After public void closeActivity() {
        if (activity != null) activity.close();
    }

    @Test public void createsAndReloadsNoteWithUnicodeAndMultilineText() {
        String text = "Grüße | café\n第二行";
        launch();
        assertEquals(0, list().getCount());
        create("  Offline note  ", text);
        launch();
        assertEquals(1, list().getCount());
        openNote(0);
        assertEquals("Offline note", field("Title").getText().toString());
        assertEquals(text, field("Write your note...").getText().toString());
    }

    @Test public void editsExistingNoteRatherThanAddingADuplicate() {
        launch();
        create("Before", "Old body");
        openNote(0);
        field("Title").setText("After");
        field("Write your note...").setText("New body");
        click("Save");
        launch();
        assertEquals(1, list().getCount());
        openNote(0);
        assertEquals("After", field("Title").getText().toString());
        assertEquals("New body", field("Write your note...").getText().toString());
    }

    @Test public void derivesUntitledNoteNameFromFirstLineAndCapsItAtFortyCharacters() {
        String firstLine = "0123456789".repeat(5);
        launch();
        create("", "  " + firstLine + "\nSecond line");
        openNote(0);
        assertEquals(firstLine.substring(0, 40), field("Title").getText().toString());
    }

    @Test public void refusesToSaveBlankNote() {
        launch();
        create("   ", " \n ");
        assertEquals("Note is empty", ShadowToast.getTextOfLatestToast());
        click("Back");
        assertEquals(0, list().getCount());
        assertTrue(prefs.getString("data", "").isEmpty());
    }

    @Test public void cancelKeepsNoteAndConfirmedDeletePersists() {
        launch();
        create("Keep until confirmed", "Body");
        openNote(0);
        click("Delete");
        confirmDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        launch();
        assertEquals(1, list().getCount());
        openNote(0);
        click("Delete");
        confirmDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        launch();
        assertEquals(0, list().getCount());
    }

    @Test public void loadsValidNotesNewestFirstDespiteMalformedRows() {
        prefs.edit().putString("data", "1|100|T2xk|\nbad\nX|999|QmFk|\n2|200|TmV3|").commit();
        launch();
        assertEquals(2, list().getCount());
        openNote(0);
        assertEquals("New", field("Title").getText().toString());
        click("Back");
        openNote(1);
        assertEquals("Old", field("Title").getText().toString());
    }

    private void launch() {
        closeActivity();
        activity = Robolectric.buildActivity(MainActivity.class).setup();
    }

    private void create(String title, String text) {
        click("+ New note");
        field("Title").setText(title);
        field("Write your note...").setText(text);
        click("Save");
    }

    private void openNote(int index) {
        ListView notes = list();
        assertTrue(notes.performItemClick(null, index, notes.getItemIdAtPosition(index)));
    }

    private ListView list() {
        return (ListView) find("note list", view -> view instanceof ListView);
    }

    private EditText field(String hint) {
        return (EditText) find(hint, view -> view instanceof EditText
                && hint.contentEquals(((EditText) view).getHint()));
    }

    private void click(String label) {
        View button = find(label, view -> view instanceof Button
                && label.contentEquals(((Button) view).getText()));
        assertTrue(button.performClick());
    }

    private AlertDialog confirmDialog() {
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(dialog);
        assertTrue(dialog.isShowing());
        return dialog;
    }

    private View find(String label, Predicate<View> matches) {
        View view = findIn(activity.get().findViewById(android.R.id.content), matches);
        assertNotNull("Missing view: " + label, view);
        return view;
    }

    private static View findIn(View view, Predicate<View> matches) {
        if (matches.test(view)) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = findIn(group.getChildAt(index), matches);
                if (found != null) return found;
            }
        }
        return null;
    }
}
