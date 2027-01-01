package dev.yucktheslime.tensurahearthwright.data;

import java.util.List;

/** A full reptile has exactly one mutually exclusive pair of eyes. Legacy/missing/invalid values use side eyes. */
public enum ReptileEyePlacement {
    SIDE("eyes_side"), FRONT("eyes_front");
    public static final String SLOT="reptile_eye_placement";
    public static final List<String> OPTIONS=List.of(SIDE.id,FRONT.id);
    private final String id;
    ReptileEyePlacement(String id){this.id=id;}
    public String id(){return id;}
    public static ReptileEyePlacement fromId(String id){return FRONT.id.equals(id)?FRONT:SIDE;}
}
