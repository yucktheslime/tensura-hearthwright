package dev.yucktheslime.tensurahearthwright.data;

import java.util.List;

/** Visual-only progression accents on the existing modular MCA meshes. Neither race mechanics,
 * native Tensura evolution requirements nor approved True Dragon models are modified. */
public final class BaseRaceStageAppearance {
    private BaseRaceStageAppearance(){}
    public static int rank(String id){
        if(id==null)return 0;
        if(AscensionAppearance.ids().contains(id))return Math.min(4,AscensionAppearance.rank(id));
        if(AddonRaceAppearance.ids().contains(id))return AddonRaceAppearance.rank(id);
        return switch(id){
            case "tensura:beast_lord","tensura:harpy_queen","tensura:kijin","tensura:enlightened_ogre","tensura:hobgoblin",
                 "tensura:ancient_giant","tensura:high_orc","tensura:orc_lord","tensura:dragonewt","tensura:enlightened_merfolk",
                 "tensura:enlightened_elf","tensura:enlightened_human","tensura:enlightened_dwarf","tensura:metal_slime",
                 "tensura:vampire","tensura:wight_king","tensura:greater_daemon" -> 1;
            case "tensura:spirit_beast","tensura:spirit_bird","tensura:mystic_oni","tensura:wicked_oni","tensura:enlightened_hobgoblin",
                 "tensura:spirit_boar","tensura:orc_disaster","tensura:true_dragonewt","tensura:merfolk_saint","tensura:elf_saint",
                 "tensura:human_saint","tensura:dwarf_saint","tensura:demon_slime","tensura:vampire_overcomer",
                 "tensura:spirit_skeleton","tensura:arch_daemon" -> 2;
            case "tensura:spirit_oni","tensura:death_oni","tensura:hobgoblin_saint","tensura:vampire_lord","tensura:daemon_lord" -> 3;
            case "tensura:divine_beast","tensura:divine_bird","tensura:divine_oni","tensura:divine_fighter","tensura:divine_giant",
                 "tensura:divine_boar","tensura:divine_dragon","tensura:divine_fish","tensura:divine_elf","tensura:divine_human",
                 "tensura:divine_dwarf","tensura:god_slime","tensura:divine_vampire","tensura:divine_skeleton","tensura:devil_lord" -> 4;
            default->0;
        };
    }
    public static float partScale(String race,String slot){
        int r=rank(race); if(r==0)return 1;
        return switch(slot){case "tail","tail_detail","horns","wings"->1+.07f*r;case "ears"->1+.035f*r;default->1;};
    }
    public static List<String> accents(String race){
        int r=rank(race);if(r==0||AscensionAppearance.ids().contains(race)||AddonRaceAppearance.ids().contains(race))return List.of();
        if(race.contains("orc")||race.contains("boar")||race.contains("giant"))return List.of("cultivation_shoulders");
        // No automatically inherited crown on humans, dwarves, elves, goblins or slimes.
        return List.of();
    }
}
