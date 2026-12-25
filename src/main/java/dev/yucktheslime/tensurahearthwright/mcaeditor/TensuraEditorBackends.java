package dev.yucktheslime.tensurahearthwright.mcaeditor;

/** Holds the backend used by both the page and the packet handler. */
public final class TensuraEditorBackends {
    private static final TensuraEditorBackend ACTIVE = new HearthwrightEditorBackend();

    private TensuraEditorBackends() {
    }

    public static TensuraEditorBackend get() {
        return ACTIVE;
    }
}

