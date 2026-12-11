package co.vimagox.abanico.app;

import org.junit.After;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;

public class StateTest {
    private final State state = new State("abanico-state-test");

    @After
    public void forget() {
        state.clear();
    }

    @Test
    public void recents_newestFirst_eachOnce_atMostEight() {
        for (int i = 0; i < 10; i++) state.opened("c" + i);
        state.opened("c5");
        assertEquals(State.RECENTS, state.recents().size());
        assertEquals(Arrays.asList("c5", "c9", "c8", "c7", "c6", "c4", "c3", "c2"), state.recents());
    }

    @Test
    public void aKey_isMadeSafeForPreferences() {
        assertEquals("acme-components", State.sanitize("  Acme Components! "));
        assertEquals("default", State.sanitize("///"));
    }
}
