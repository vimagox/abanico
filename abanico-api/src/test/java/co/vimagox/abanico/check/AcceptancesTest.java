package co.vimagox.abanico.check;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AcceptancesTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void aMissingFile_isNoneAccepted() throws Exception {
        Acceptances a = new Acceptances(tmp.getRoot().toPath().resolve("abanico/accepted.txt"));
        assertTrue(a.all().isEmpty());
        assertFalse(a.isAccepted("Controls/Button"));
    }

    @Test
    public void accepting_writesOneLineAComponent_byId_andReadsItBack() throws Exception {
        Path file = tmp.getRoot().toPath().resolve("abanico/accepted.txt");
        Acceptances a = new Acceptances(file);
        a.accept("Controls/Fields/TextField", "Ada");
        a.accept("Controls/Buttons/Button", "Grace, the second");

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertTrue(lines.get(0).startsWith("#"));
        // sorted by id, so a change is one line in a diff
        assertTrue(lines.get(2).startsWith("Controls/Buttons/Button = Grace  the second, 20"));
        assertTrue(lines.get(3).startsWith("Controls/Fields/TextField = Ada, 20"));

        Acceptances again = new Acceptances(file);
        assertEquals("Ada", again.of("Controls/Fields/TextField").by());
        assertEquals(10, again.of("Controls/Fields/TextField").day().length());
        assertEquals(2, again.all().size());
    }

    @Test
    public void withdrawing_takesTheLineAway_andKeepsWhatOthersWroteMeanwhile() throws Exception {
        Path file = tmp.getRoot().toPath().resolve("accepted.txt");
        Acceptances a = new Acceptances(file);
        a.accept("A/One", "Ada");
        // another hand (a pull) adds a line after this one was read
        Files.write(file, "A/Two = Grace, 2026-01-01T00:00:00Z\n".getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
        a.withdraw("A/One");
        assertNull(a.of("A/One"));
        assertEquals("Grace", a.of("A/Two").by());
        assertEquals("2026-01-01", a.of("A/Two").day());
    }

    @Test
    public void aLine_isItsIdToTheLastEquals_thenWhoWhenAndItsLook() {
        Acceptances.Acceptance a = Acceptances.parse("  Odd/A = B = Ada, 2026-12-13T10:00:00Z ");
        assertEquals("Odd/A = B", a.component());
        assertEquals("Ada", a.by());
        assertEquals("2026-12-13T10:00:00Z", a.at());
        assertNull(a.look());
        Acceptances.Acceptance b = Acceptances.parse("A/B = Ada, 2026-12-13T10:00:00Z, fx8:0123456789abcdef");
        assertEquals("Ada", b.by());
        assertEquals("fx8:0123456789abcdef", b.look());
        assertNull(Acceptances.parse("# a comment"));
        assertNull(Acceptances.parse("no equals here"));
        assertEquals("", Acceptances.parse("A = Ada").at());
    }

    @Test
    public void aComponent_isChangedSinceAccepted_onlyWhenItsLookDiffers_onTheSameJavaFx() {
        Acceptances.Acceptance a = new Acceptances.Acceptance("A", "Ada", "2026-12-13T10:00:00Z", "fx8:aaaa");
        assertEquals(Acceptances.Status.NOT_YET, Acceptances.status(null, "fx8:aaaa"));
        assertEquals(Acceptances.Status.ACCEPTED, Acceptances.status(a, "fx8:aaaa"));
        assertEquals(Acceptances.Status.CHANGED, Acceptances.status(a, "fx8:bbbb"));
        assertEquals(Acceptances.Status.ACCEPTED_ELSEWHERE, Acceptances.status(a, "fx21:bbbb"));
        assertEquals(Acceptances.Status.ACCEPTED, Acceptances.status(new Acceptances.Acceptance("A", "Ada", ""), "fx8:bbbb"));
    }

    @Test
    public void aList_isItsIds_inOrder_withoutCommentsOrRepeats() throws Exception {
        Path list = tmp.getRoot().toPath().resolve("0.1.txt");
        Files.write(list, Arrays.asList("# 0.1", "Controls/Fields/TextField", "", "Controls/Buttons/Button  # the kinds",
                "Controls/Fields/TextField"), StandardCharsets.UTF_8);
        assertEquals(Arrays.asList("Controls/Fields/TextField", "Controls/Buttons/Button"), Acceptances.readList(list));
        assertTrue(Acceptances.readList(tmp.getRoot().toPath().resolve("none.txt")).isEmpty());
    }
}
