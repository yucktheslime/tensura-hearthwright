package dev.yucktheslime.tensurahearthwright.mcaeditor;

/** Which rows of a list fit. If not all fit, one row of space is given to the scroll buttons. Pure Java. */
public record RowWindow(int first, int count, int total) {
    public static RowWindow of(int total, int capacity, int offset) {
        int room = Math.max(1, capacity);
        if (total <= room) {
            return new RowWindow(0, Math.max(0, total), total);
        }
        int count = Math.max(1, room - 1);
        return new RowWindow(Math.clamp(offset, 0, total - count), count, total);
    }

    public boolean scrolls() {
        return count < total;
    }

    public boolean canScroll(int step) {
        int moved = first + step;
        return scrolls() && moved >= 0 && moved <= total - count;
    }
}

