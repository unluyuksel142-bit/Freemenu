package de.freemenu;

/** Einfaches Textfeld (Zustand). */
public class Field {
    public String text;
    public final int max;

    public Field(String initial, int max) {
        this.text = initial;
        this.max = max;
    }
}
