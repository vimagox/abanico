package com.example.tag;

import javafx.css.PseudoClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** What a Tag does, with JavaFX alone: its look is checked in the workbench (TagLookTest). */
public class TagTest {

    @BeforeClass
    public static void toolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    private static <T> T fx(Callable<T> work) throws Exception {
        return WaitForAsyncUtils.asyncFx(work).get(30, TimeUnit.SECONDS);
    }

    private static boolean shows(Tag tag, String pseudoClass) {
        return tag.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    @Test
    public void itIsNeutralUnlessToldOtherwise() throws Exception {
        Tag tag = fx(() -> new Tag("Draft"));
        assertEquals(Tag.Tone.NEUTRAL, tag.getTone());
        assertFalse(shows(tag, "info") || shows(tag, "warning") || shows(tag, "error"));
    }

    @Test
    public void itShowsOneToneAtATime() throws Exception {
        Tag tag = fx(() -> new Tag("Late", Tag.Tone.WARNING));
        assertTrue(shows(tag, "warning"));
        fx(() -> { tag.setTone(Tag.Tone.ERROR); return null; });
        assertTrue(shows(tag, "error"));
        assertFalse(shows(tag, "warning"));
    }

    @Test
    public void noToneIsNeutral() throws Exception {
        Tag tag = fx(() -> new Tag("Late", Tag.Tone.WARNING));
        fx(() -> { tag.setTone(null); return null; });
        assertEquals(Tag.Tone.NEUTRAL, tag.getTone());
        assertFalse(shows(tag, "warning"));
    }
}
