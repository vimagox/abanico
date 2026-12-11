package co.vimagox.abanico;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import org.junit.Test;

import java.util.Arrays;
import java.util.function.Consumer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class VariantContextTest {
    enum Tone { GOOD, BAD }

    @Test
    public void inputsAreDeclaredInOrder_withTheirKinds() {
        VariantContext ctx = new VariantContext();
        ctx.text("Text", "hi");
        ctx.bool("On", true);
        ctx.integer("Count", 3, 0, 10);
        ctx.number("Size", 1.5);
        ctx.choice("Tone", Tone.GOOD);
        ctx.color("Fill", Color.ORANGE);
        StringBuilder kinds = new StringBuilder();
        for (Input<?> i : ctx.inputs()) kinds.append(i.name()).append(':').append(i.kind()).append(' ');
        assertEquals("Text:TEXT On:BOOLEAN Count:INTEGER Size:NUMBER Tone:CHOICE Fill:COLOR ", kinds.toString());
        assertEquals(Arrays.asList(Tone.GOOD, Tone.BAD), ctx.input("Tone").options());
        assertTrue(ctx.input("Count").bounded());
        assertEquals("#FFA500", ctx.input("Fill").text());
    }

    @Test
    public void aPropertyOfTheNode_isAnInputOfItsValuesKind() {
        VariantContext ctx = new VariantContext();
        assertEquals(Input.Kind.TEXT, ctx.input("a", new SimpleStringProperty("x")).kind());
        assertEquals(Input.Kind.BOOLEAN, ctx.input("b", new SimpleBooleanProperty()).kind());
        assertEquals(Input.Kind.NUMBER, ctx.input("c", new SimpleDoubleProperty()).kind());
        assertEquals(Input.Kind.CHOICE, ctx.input("d", new SimpleObjectProperty<>(Tone.BAD)).kind());
        assertEquals(Input.Kind.COLOR, ctx.input("e", new Rectangle().fillProperty()).kind());
        assertEquals(Input.Kind.OTHER, ctx.input("f", new SimpleObjectProperty<Object>(new Object())).kind());
        Input<Number> slider = ctx.input("g", new SimpleDoubleProperty(5), 0, 11);
        slider.setValue(20);
        assertEquals(11.0, slider.get().doubleValue(), 0);
    }

    @Test
    public void presetsReplaceTheValuesTheVariantStartsWith() {
        VariantContext ctx = new VariantContext().preset("Text", "bye").preset("Tone", "bad").preset("Fill", "#F2465B");
        StringProperty text = ctx.text("Text", "hi");
        ObjectProperty<Tone> tone = ctx.choice("Tone", Tone.GOOD);
        ObjectProperty<Color> fill = ctx.color("Fill", Color.WHITE);
        assertEquals("bye", text.get());
        assertSame(Tone.BAD, tone.get());
        assertEquals(Color.web("#F2465B"), fill.get());
        assertEquals("hi", ctx.input("Text").initial());
        ctx.reset();
        assertEquals("hi", text.get());
        assertSame(Tone.GOOD, tone.get());
    }

    @Test
    public void valuesMakeTheVariantAgain() {
        VariantContext first = new VariantContext();
        first.text("Text", "hi").set("changed");
        first.integer("Count", 1).set(7);
        VariantContext again = new VariantContext().preset(first.values());
        assertEquals("changed", again.text("Text", "hi").get());
        assertEquals(7, again.integer("Count", 1).get());
    }

    @Test
    public void badValuesAndTwoInputsOfOneNameAreRefused() {
        VariantContext ctx = new VariantContext();
        ctx.choice("Tone", Tone.GOOD);
        try {
            ctx.input("Tone").setValue("ugly");
            fail();
        } catch (IllegalArgumentException expected) {
            // not a choice
        }
        try {
            ctx.text("Tone", "x");
            fail();
        } catch (IllegalArgumentException expected) {
            // taken
        }
        ctx.integer("Count", 5, 0, 10);
        ctx.input("Count").setValue("12");
        assertEquals(10, ((Number) ctx.input("Count").get()).intValue());
    }

    @Test
    public void outputsAreLoggedInOrder() {
        VariantContext ctx = new VariantContext();
        Consumer<String> picked = ctx.output("picked");
        SimpleDoubleProperty value = ctx.watch("value", new SimpleDoubleProperty(1));
        ctx.handler("action");
        picked.accept("one");
        value.set(2.5);
        ctx.<ActionEvent>handler("action").handle(new ActionEvent());
        assertEquals(Arrays.asList("picked", "value", "action"), ctx.outputNames());
        assertEquals("[picked: one, value: 2.5, action: ACTION]", ctx.outputs().toString());
        assertEquals(3, ctx.outputs().get(2).number());
        assertEquals(1, ctx.outputs("value").size());
    }

    @Test
    public void aVariantIsMadeWithTheContextItIsGiven() {
        Catalog catalog = new Catalog();
        VariantSpec spec = catalog.component("Shapes", "Box").variantWith("Sized", ctx -> {
            Rectangle r = new Rectangle(10, 10);
            r.widthProperty().bind(ctx.number("Width", 10, 1, 100));
            return r;
        });
        Node plain = spec.create();
        assertEquals(10, ((Rectangle) plain).getWidth(), 0);
        VariantContext ctx = new VariantContext(spec).preset("Width", 42);
        Rectangle wide = (Rectangle) spec.create(ctx);
        assertEquals(42, wide.getWidth(), 0);
        assertSame(spec, ctx.variant());
        assertNull(new VariantContext().variant());
    }

    @Test
    public void aClassVariant_canTakeTheContext() {
        Catalog catalog = new Catalog();
        VariantSpec spec = catalog.component("Shapes", "Box").variant(new Variant() {
            @Override
            public String getTitle() {
                return "With inputs";
            }

            @Override
            public Node getComponent(VariantContext context) {
                Rectangle r = new Rectangle();
                r.heightProperty().bind(context.integer("Height", 3));
                return r;
            }
        });
        VariantContext ctx = new VariantContext(spec);
        spec.create(ctx);
        assertEquals(1, ctx.inputs().size());
    }
}
