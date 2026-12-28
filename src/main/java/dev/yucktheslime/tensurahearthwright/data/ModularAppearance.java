package dev.yucktheslime.tensurahearthwright.data;

import java.util.*;

/** Persist this separately from AppearanceGenetics; never randomize on render. */
public record ModularAppearance(Map<String,String> selected, int furRgb,int furTipRgb,int beardRgb,
                                int hornRgb,int featherRgb,int scaleRgb, boolean nativeHair,
                                String nativeHairId,float statureGene) {
    public static final List<Integer> FUR_PALETTE=List.of(0x2c2625,0x594433,0x8c6245,0xb68e59,0xd7a76a,0xe5d8c1,0xe5e3e0,0x7b7f86,0x455266,0xaa522d,0xc98e33,0xc5a5d2);
    public static final List<Integer> FEATURE_PALETTE=List.of(0x28272b,0x543b38,0x925b45,0xc8b18c,0xe6dbc6,0x649586,0x487eaa,0x8c5eaa,0xb1535c,0xc5aa57,0x909da1,0xf0e3d4);
    public ModularAppearance{
        Map<String,String> clean=new LinkedHashMap<>();
        if(selected!=null)for(String slot:ModularTraitCatalog.EDITABLE_SLOTS){
            String id=selected.get(slot);
            if(id!=null && id.matches("[a-z0-9_]{1,96}"))clean.put(slot,id);
        }
        selected=Map.copyOf(clean);
        furRgb &= 0xffffff;furTipRgb &= 0xffffff;beardRgb &= 0xffffff;hornRgb &= 0xffffff;featherRgb &= 0xffffff;scaleRgb &= 0xffffff;
        nativeHairId=nativeHairId!=null&&nativeHairId.matches("[a-z0-9_]{1,96}")?nativeHairId:"anime_layered_medium";
        statureGene=Float.isFinite(statureGene)?Math.max(.9f,Math.min(1.1f,statureGene)):1f;
    }
    public static ModularAppearance defaults(String race,String subtype,String secondary,boolean humanoid,long seed,int hairColor,int accentColor){
        Random rng=new Random(seed);
        Map<String,String> choices=new LinkedHashMap<>();
        var options=ModularTraitCatalog.options(race,subtype,secondary,humanoid,true);
        for(var e:options.entrySet()){
            List<String> models=e.getValue();
            if(e.getKey().equals(ReptileEyePlacement.SLOT)){
                // Always side eyes by default. Do not consume the existing appearance RNG.
                choices.put(ReptileEyePlacement.SLOT,ReptileEyePlacement.SIDE.id());
            }else if(e.getKey().equals("beard")){
                choices.put("beard",subtype.startsWith("dwarf:")?"beard_dwarf_braided":rng.nextInt(5)==0?models.get(1+rng.nextInt(models.size()-2)):"none");
            }else{
                // Distinct genuine geometry options, avoid default disappearance.
                choices.put(e.getKey(),models.get(rng.nextInt(models.size()-1)));
            }
        }
        int fur=rng.nextBoolean()?hairColor:FUR_PALETTE.get(rng.nextInt(FUR_PALETTE.size()));
        int tip=FEATURE_PALETTE.get(rng.nextInt(FEATURE_PALETTE.size()));
        return new ModularAppearance(choices,fur,tip,hairColor,accentColor,
            accentColor,accentColor,false,"anime_layered_medium",.94f+rng.nextFloat()*.12f);
    }
    /**
     * Returns this appearance with the beard slot forced to "none" (so the Dwarf subtype default
     * beard_dwarf_braided is suppressed too), or this instance unchanged if already "none".
     */
    public ModularAppearance withoutBeard(){
        if("none".equals(selected.get("beard")))return this;
        Map<String,String> m=new LinkedHashMap<>(selected);
        m.put("beard","none");
        return new ModularAppearance(m,furRgb,furTipRgb,beardRgb,hornRgb,featherRgb,scaleRgb,nativeHair,nativeHairId,statureGene);
    }
    public ModularAppearance validateFor(String race,String subtype,String secondary,boolean humanoid,boolean adult) {
        var allowed=ModularTraitCatalog.options(race,subtype,secondary,humanoid,adult);
        Map<String,String> valid=new LinkedHashMap<>();
        for(var e:selected.entrySet())if(allowed.getOrDefault(e.getKey(),List.of()).contains(e.getValue()))valid.put(e.getKey(),e.getValue());
        return new ModularAppearance(valid,furRgb,furTipRgb,beardRgb,hornRgb,featherRgb,scaleRgb,nativeHair,nativeHairId,statureGene);
    }
    public static ModularAppearance inherit(ModularAppearance a,ModularAppearance b,String race,String subtype,String secondary,boolean humanoid,long seed){
        if(a==null)return b==null?defaults(race,subtype,secondary,humanoid,seed,0x594433,0xc8b18c):b.validateFor(race,subtype,secondary,humanoid,true);
        if(b==null)return a.validateFor(race,subtype,secondary,humanoid,true);
        Random rng=new Random(seed);
        var allowed=ModularTraitCatalog.options(race,subtype,secondary,humanoid,true);
        Map<String,String> traits=new LinkedHashMap<>();
        for(var e:allowed.entrySet()){
            List<String> candidates=new ArrayList<>();
            for(var parent:List.of(a,b)){
                String id=parent.selected.get(e.getKey());
                if(id!=null && e.getValue().contains(id))candidates.add(id);
            }
            if(!candidates.isEmpty())traits.put(e.getKey(),candidates.get(rng.nextInt(candidates.size())));
            else if(!e.getKey().equals("beard"))traits.put(e.getKey(),e.getValue().get(0));
        }
        // Inherit facial hair propensity/shape, but do not render until MCA adulthood.
        return new ModularAppearance(traits,inheritColor(a.furRgb,b.furRgb,rng),inheritColor(a.furTipRgb,b.furTipRgb,rng),
           inheritColor(a.beardRgb,b.beardRgb,rng),inheritColor(a.hornRgb,b.hornRgb,rng),
           inheritColor(a.featherRgb,b.featherRgb,rng),inheritColor(a.scaleRgb,b.scaleRgb,rng),false,
           rng.nextBoolean()?a.nativeHairId:b.nativeHairId,(a.statureGene+b.statureGene)*.5f+(rng.nextFloat()-.5f)*.04f);
    }
    private static int inheritColor(int a,int b,Random r){
        int k=r.nextInt(4);if(k==0)return a;if(k==1)return b;
        float t=k==2?.35f:.65f;
        int value=0;for(int shift:new int[]{16,8,0})value|=Math.round(((a>>shift)&255)*(1-t)+((b>>shift)&255)*t)<<shift;
        return value;
    }
    public int tintFor(String model,int skin,int hair,int eye,int accent){
        String slot=ModularTraitCatalog.slot(model);
        String field=ModularTraitCatalog.tint(model);
        int rgb=switch(slot){
            case "beard"->beardRgb;
            case "horns"->hornRgb;
            case "wings","crest","limb_fin"->featherRgb;
            // Esau: every NPC tail, including its tip, uses the current hair color.
            case "tail","tail_detail"->hair;
            case "ears"->field.equals("skin")?skin:field.equals("accent")?featherRgb:furRgb;
            case "mane"->furRgb;
            default->switch(field){case "skin"->skin;case "hair"->hair;case "eye"->eye;case "accent"->accent;default->0xffffff;};
        };
        return 0xff000000|(rgb&0xffffff);
    }
    public static boolean dwarf(String subtype){return subtype!=null&&subtype.startsWith("dwarf:");}
    /** Use MCA's existing dwarfism trait for dwarves; no second dwarf factor. Age applied by MCA once. */
    public float extraHeightMultiplier(String subtype,boolean mcaDwarfismApplied){
        if(dwarf(subtype))return mcaDwarfismApplied?1f:.65f;
        if(subtype==null)return statureGene;
        if(subtype.startsWith("giant:"))return 1.45f*statureGene;
        if(subtype.equals("goblin:classic"))return .80f*statureGene;
        if(subtype.startsWith("ogre:"))return 1.10f*statureGene;
        return statureGene;
    }
    public float extraWidthMultiplier(String subtype,boolean mcaDwarfismApplied){
        if(dwarf(subtype))return mcaDwarfismApplied?1f:.85f;
        if(subtype!=null&&subtype.startsWith("giant:"))return 1.25f;
        if(subtype!=null&&subtype.startsWith("orc:"))return 1.13f;
        return 1f;
    }
    /** JSON/NBT-ready named fields; future versions can default missing fields. */
    public Map<String,String> toFields(){
        Map<String,String> m=new LinkedHashMap<>();m.put("schema","1");
        selected.forEach((k,v)->m.put("trait_"+k,v));
        m.put("fur",Integer.toHexString(furRgb));m.put("tip",Integer.toHexString(furTipRgb));
        m.put("beard",Integer.toHexString(beardRgb));m.put("horn",Integer.toHexString(hornRgb));
        m.put("feather",Integer.toHexString(featherRgb));m.put("scale",Integer.toHexString(scaleRgb));
        m.put("nativeHair",Boolean.toString(nativeHair));m.put("nativeHairId",nativeHairId);m.put("stature",Float.toString(statureGene));
        return Map.copyOf(m);
    }
    public static ModularAppearance fromFields(Map<String,String> m,ModularAppearance fallback){
        if(m==null||!m.containsKey("schema")||!m.get("schema").equals("1"))return fallback;
        Map<String,String> selected=new LinkedHashMap<>();
        for(String s:ModularTraitCatalog.EDITABLE_SLOTS){String id=m.get("trait_"+s);if(id!=null)selected.put(s,id);}
        float stature=fallback.statureGene;try{stature=Float.parseFloat(m.getOrDefault("stature",Float.toString(stature)));}catch(NumberFormatException ignored){}
        return new ModularAppearance(selected,color(m,"fur",fallback.furRgb),color(m,"tip",fallback.furTipRgb),
        color(m,"beard",fallback.beardRgb),color(m,"horn",fallback.hornRgb),color(m,"feather",fallback.featherRgb),color(m,"scale",fallback.scaleRgb),
        Boolean.parseBoolean(m.getOrDefault("nativeHair","false")),m.getOrDefault("nativeHairId","anime_layered_medium"),stature);
    }
    private static int color(Map<String,String> m,String k,int fallback){
        try{return Integer.parseInt(m.getOrDefault(k,Integer.toHexString(fallback)),16)&0xffffff;}catch(NumberFormatException e){return fallback;}
    }
}
