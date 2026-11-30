package com.vin.easyknack.nodes;

/** Built-in palette categories are checked by javac, not looked up by name. */
public enum NodeCategory {
    INPUT("Inputs"), OUTPUT("Outputs"), GENERATOR("Generators"), EFFECT("Effects"),
    ANALYSIS("Analysis"), SPECTRAL("Spectrum"), MIDI("MIDI"), TRIGGER("Trigger"),
    ROUTING("Routing"), MATH("Math"), VECTOR("Vector"), BUFFER("Buffers"),
    /** Source-plugin aliases; excluded from category selectors. */
    @Deprecated IO("Inputs"), @Deprecated CONVERTER("Math"), @Deprecated MODULATION("Trigger");
    private final String path;
    NodeCategory(String path) { this.path = path; }
    public NodeCategory canonical(){return switch(this){case IO->INPUT;case CONVERTER->MATH;case MODULATION->TRIGGER;default->this;};}
    public static NodeCategory[] choices(){return java.util.Arrays.stream(values()).filter(c->c.canonical()==c).toArray(NodeCategory[]::new);}
    public static java.util.List<String> menuOrder(){return java.util.List.of(INPUT,GENERATOR,EFFECT,ROUTING,MATH,VECTOR,TRIGGER,MIDI,BUFFER,SPECTRAL,ANALYSIS,OUTPUT).stream().map(NodeCategory::path).toList();}
    public String path() { return NodeText.text("category." + canonical().name(), path); }
    public boolean matches(String value) {
        if(value==null)return false;
        if(canonical().name().equalsIgnoreCase(value)||name().equalsIgnoreCase(value))return true;
        if(this==ROUTING&&java.util.Set.of("Groups","Group","Audio / Groups").contains(value))return true;
        for(var locale:java.util.List.of(java.util.Locale.ENGLISH,java.util.Locale.GERMAN)){
            var bundle=java.util.ResourceBundle.getBundle("nodes",locale);String key="category."+canonical().name();
            if(bundle.containsKey(key)&&bundle.getString(key).equals(value))return true;
        }
        return path.equals(value) || path().equals(value) || (this == MATH && "Math".equals(value))
                || (this == ROUTING && "Mixing & Routing".equals(value))
                || (this == MATH && ("Math & Mapping".equals(value)||"Converters".equals(value)))
                || (this == INPUT && "Input / Output".equals(value))
                || (this == TRIGGER && "Modulation".equals(value))
                || (this == SPECTRAL && "Spectral".equals(value));
    }
    public static String stableId(String value){for(var category:choices())if(category.matches(value))return category.canonical().name();return value;}
    public static String catalogPath(String value) {
        for (var category : values()) if (category.matches(value)) return category.path();
        return value;
    }
}


