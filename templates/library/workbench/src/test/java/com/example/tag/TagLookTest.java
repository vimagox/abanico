package com.example.tag;

import co.vimagox.abanico.check.FxStarter;
import co.vimagox.abanico.test.ResolvedLook;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

/**
 * How each tone of a Tag looks, read from the styles JavaFX resolved: the same on every machine and every JavaFX the library
 * supports, where a picture would differ. A rule that stops applying on one of them is what this catches.
 */
public class TagLookTest {

    private static ResolvedLook look(Tag.Tone tone) throws Exception {
        Tag tag = FxStarter.call(() -> new Tag("Late", tone), 30);      // on the JavaFX thread
        return ResolvedLook.read(tag).look();
    }

    @Test
    public void everyToneLooksApart() throws Exception {
        Map<String, ResolvedLook> tones = new LinkedHashMap<>();
        for (Tag.Tone tone : Tag.Tone.values()) tones.put(tone.name(), look(tone));
        ResolvedLook.assertLooksApart(tones);       // names the two that look the same
    }

    @Test
    public void aWarningIsAmber() throws Exception {
        ResolvedLook warning = look(Tag.Tone.WARNING);
        assertEquals("#FFF3E0", warning.fill());
        assertEquals("#7A3E00", warning.text());
    }
}
