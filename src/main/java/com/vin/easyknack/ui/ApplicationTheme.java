package com.vin.easyknack.ui;

import java.awt.Color;
import java.nio.file.Path;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.GLNodeStyle;
import com.vingame.glswing.ui.GLTheme;
import com.vingame.glswing.ui.GLThemeLoader;

/** One standard GLSwing theme for both control geometry and application colors. */
public final class ApplicationTheme {
    public static final String DEFAULT_RESOURCE = "/easyknack-slider-mint.gltheme";
    public record TitleColors(Color light, Color dark) { }
    private final GLTheme theme;
    private final GLTheme defaults;
    private final GLTheme unrounded;
    private static final class Default { static ApplicationTheme INSTANCE = loadConfigured(); }
    public static ApplicationTheme current() { return Default.INSTANCE; }
    public static void activate(ApplicationTheme theme){Default.INSTANCE=theme;}
    public static ApplicationTheme loadSelection(String id){
        id=normalizeSelection(id);
        if(id.startsWith("classpath:"))return new ApplicationTheme(GLThemeLoader.loadResource(id.substring(10)),GLThemeLoader.loadResource("/easyknack.gltheme"));
        return load(id.isBlank()?null:Path.of(id));
    }
    static String normalizeSelection(String id){
        return switch(id){
            case "", "classpath:/easyknack.gltheme", "classpath:/easyknack-blue.gltheme",
                 "classpath:/easyknack-darkblue.gltheme", "classpath:/easyknack-slider-mint-nodes.gltheme" -> "classpath:"+DEFAULT_RESOURCE;
            case "classpath:/easyknack-light.gltheme" -> "classpath:/easyknack-light-mint.gltheme";
            default -> id;
        };
    }
    private ApplicationTheme(GLTheme theme, GLTheme defaults) { this(theme,defaults,theme); }
    private ApplicationTheme(GLTheme theme,GLTheme defaults,GLTheme unrounded){this.theme=theme;this.defaults=defaults;this.unrounded=unrounded;}
    private static ApplicationTheme loadConfigured() {
        String file = ApplicationSettings.theme();
        if(file.startsWith("classpath:"))return loadSelection(file).withConfiguredCorners();
        if(!file.isBlank()&&!java.nio.file.Files.isRegularFile(Path.of(file)))file="";
        return load(file.isBlank() ? null : Path.of(file)).withConfiguredCorners();
    }
    /** File themes are read afresh; missing application colors inherit the bundled palette. */
    public static ApplicationTheme load(Path file) {
        var defaults = GLThemeLoader.loadResource("/easyknack.gltheme");
        var selected = file == null ? GLThemeLoader.loadResource(DEFAULT_RESOURCE) : GLThemeLoader.load(file);
        System.out.println("EasyKnack theme: " + (file == null ? "classpath:" + DEFAULT_RESOURCE : file.toAbsolutePath().normalize()));
        return new ApplicationTheme(selected, defaults);
    }
    public GLTheme theme() { return theme; }
    private ApplicationTheme withConfiguredCorners(){return withCornerRadii(
        com.vin.easyknack.app.ApplicationSettings.nodeCornerRadius(unrounded.values().getFloat("node.cornerRadius",9)),
        com.vin.easyknack.app.ApplicationSettings.controlCornerRadius(unrounded.sliderStyle().cornerRadius()));}
    public ApplicationTheme withCornerRadii(double nodes,double controls){return new ApplicationTheme(unrounded.withCornerRadii((float)nodes,(float)controls),defaults,unrounded);}
    public ApplicationTheme withRounding(double nodes,double editors){return new ApplicationTheme(unrounded.withCornerRadiusFactors((float)nodes,(float)editors),defaults,unrounded);}
    public Color color(String key) {
        String fullKey = "easyknack." + key;
        var selected=theme.values().getColor(fullKey,null);
        return selected!=null?selected:defaults.values().getColor(fullKey);
    }
    public TitleColors title(NodeKind category) {
        return new TitleColors(color("node." + category.name() + ".title.light"), color("node." + category.name() + ".title.dark"));
    }
    @Deprecated public TitleColors title(NodeCategory category) {return title(switch(category){case GENERATOR,EFFECT,IO,ROUTING,BUFFER->NodeKind.AUDIO;case MIDI->NodeKind.MIDI;case ANALYSIS->NodeKind.ANALYSIS;default->NodeKind.VALUE;});}
    public Color signal(SignalCategory category) { return color("signal." + category); }
    public GLNodeStyle nodeStyle(GLTheme base, NodeKind category) {
        var colors = title(category);
        var text = color("node.title.text");
        String hex = String.format("#%06X", text.getRGB() & 0xFFFFFF);
        return GLNodeStyle.fromTheme(base.withValues(base.values().with("node.titleText", hex)))
                .withTitleGradient(colors.light(), colors.dark());
    }
}
