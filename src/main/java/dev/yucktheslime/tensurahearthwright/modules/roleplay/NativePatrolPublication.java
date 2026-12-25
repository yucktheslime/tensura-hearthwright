package dev.yucktheslime.tensurahearthwright.modules.roleplay;

/** Publisher acceptance is not evidence of a generated or visible opportunity. */
public enum NativePatrolPublication {
    QUEUED(true,"Native quest request queued; opportunity generation and visibility are not confirmed."),
    DEDUPLICATED(true,"Native quest request already recorded; check its opportunity before retrying."),
    REJECTED_RECURSION(false,"Native quest request rejected (recursion)."),
    REJECTED_LOOP(false,"Native quest request rejected (loop)."),
    DROPPED_BACKPRESSURE(false,"Native quest request dropped (queue capacity)."),
    EXPIRED(false,"Native quest request expired."),
    NO_VILLAGE(false,"Choose an adult MCA resident with a recognized home village for this settlement event."),
    UNAVAILABLE(false,"Native quest publication unavailable; no fallback quest was created."),
    UNKNOWN(false,"Native quest publication returned an unknown status; check the native quest diagnostics.");

    private final boolean accepted;
    private final String message;
    NativePatrolPublication(boolean accepted,String message){this.accepted=accepted;this.message=message;}
    public boolean accepted(){return accepted;}
    public String message(){return message;}
    public static NativePatrolPublication fromNative(String result){
        if(result==null)return UNKNOWN;
        return switch(result){
            case "QUEUED" -> QUEUED;
            case "DEDUPLICATED" -> DEDUPLICATED;
            case "REJECTED_RECURSION" -> REJECTED_RECURSION;
            case "REJECTED_LOOP" -> REJECTED_LOOP;
            case "DROPPED_BACKPRESSURE" -> DROPPED_BACKPRESSURE;
            case "EXPIRED" -> EXPIRED;
            default -> UNKNOWN;
        };
    }
}
