package com.vin.easyknack.app;

import java.nio.file.*;
import java.util.*;
import java.util.prefs.Preferences;

/** User preferences never modify documents or command-line overrides. */
public final class ApplicationSettings {
    public static int driverDisplayRate(){return Math.max(1,Math.min(120,PREFS.getInt("driverDisplayRate",30)));}
    public static void saveDriverDisplayRate(int rate){PREFS.putInt("driverDisplayRate",Math.max(1,Math.min(120,rate)));}
    private static final Preferences PREFS=Preferences.userRoot().node("/com/vin/easyknack/ui");
    private ApplicationSettings(){}
    private static volatile Locale previewLocale;
    public static void previewLocale(Locale locale){previewLocale=locale;}
    public static Locale locale(){if(previewLocale!=null)return previewLocale;return Locale.forLanguageTag(System.getProperty("easyknack.language",PREFS.get("language",Locale.getDefault().getLanguage().equals("de")?"de":"en")));}
    public static String documentationLanguage(){
        String language=System.getProperty("easyknack.documentation.language",PREFS.get("documentationLanguage","application"));
        return Set.of("application","de","en").contains(language)?language:"application";
    }
    public static Locale documentationLocale(){var language=documentationLanguage();return language.equals("application")?locale():Locale.forLanguageTag(language);}
    public static void saveDocumentationLanguage(String language)throws java.util.prefs.BackingStoreException{
        if(!Set.of("application","de","en").contains(language))throw new IllegalArgumentException("Unsupported documentation language");
        PREFS.put("documentationLanguage",language);PREFS.flush();
    }
    public static String theme(){return System.getProperty("easyknack.theme",PREFS.get("theme",""));}
    public static void save(String language,String theme)throws Exception{PREFS.put("language",language);PREFS.put("theme",theme);PREFS.flush();}
    public static int autosaveSeconds(){return Math.max(5,Math.min(3600,PREFS.getInt("autosaveSeconds",30)));}
    public static int recoveryDays(){return Math.max(1,Math.min(365,PREFS.getInt("recoveryDays",7)));}
    public static double connectionCurvature(){double v=PREFS.getDouble("connectionCurvature",0);return Double.isFinite(v)?Math.max(0,Math.min(1,v)):0;}
    public static double nodeRounding(){return factor("nodeRounding");}
    public static double editorRounding(){return factor("editorRounding");}
    private static double factor(String key){double v=PREFS.getDouble(key,1);return Double.isFinite(v)?Math.max(0,Math.min(1,v)):1;}
    public static double nodeCornerRadius(double theme){return radius("nodeCornerRadius",theme*nodeRounding());}
    public static double controlCornerRadius(double theme){return radius("controlCornerRadius",theme*editorRounding());}
    private static double radius(String key,double fallback){double v=PREFS.getDouble(key,fallback);return Double.isFinite(v)&&v>=0&&v<=64?v:fallback;}
    public enum AudioRenderMode { REALTIME, OFFLINE_DISCARD, OFFLINE_RECORD }
    public static AudioRenderMode audioRenderMode(){
        try{return AudioRenderMode.valueOf(PREFS.get("audioRenderMode",AudioRenderMode.REALTIME.name()));}
        catch(IllegalArgumentException ignored){return AudioRenderMode.REALTIME;}
    }
    public static void saveAudioRenderMode(AudioRenderMode mode){PREFS.put("audioRenderMode",mode.name());}
    public static final double DEFAULT_OUTPUT_DB=20*Math.log10(.2);
    public static double audioOutputDb(){
        double value=PREFS.getDouble("audioOutputDb",DEFAULT_OUTPUT_DB);
        return Double.isFinite(value)&&value>=-60&&value<=0?value:DEFAULT_OUTPUT_DB;
    }
    public static boolean limitRecordingPeak(){return PREFS.getBoolean("limitRecordingPeak",false);}
    public static void saveAudioLevels(double outputDb,boolean limitRecordingPeak)throws java.util.prefs.BackingStoreException{
        if(!Double.isFinite(outputDb)||outputDb< -60||outputDb>0)throw new IllegalArgumentException("Invalid audio output level");
        PREFS.putDouble("audioOutputDb",outputDb);
        PREFS.putBoolean("limitRecordingPeak",limitRecordingPeak);
        PREFS.flush();
    }
    public static int audioSampleRate(){int value=PREFS.getInt("audioSampleRate",48000);return value>=8000&&value<=192000?value:48000;}
    public static int audioBlockFrames(){int value=PREFS.getInt("audioBlockFrames",256);return value>=32&&value<=2048&&(value&(value-1))==0?value:256;}
    public static void saveAudioFormat(int rate,int frames)throws java.util.prefs.BackingStoreException{
        if(rate<8000||rate>192000||frames<32||frames>2048||(frames&(frames-1))!=0)throw new IllegalArgumentException("Invalid audio format");
        PREFS.putInt("audioSampleRate",rate);PREFS.putInt("audioBlockFrames",frames);PREFS.flush();
    }
    public static void saveCornerRadiiAndShortcuts(double nodes,double controls,Map<String,List<com.vingame.glswing.input.GLKeyBinding>> overrides)throws java.util.prefs.BackingStoreException{
        if(!Double.isFinite(nodes)||nodes<0||nodes>64||!Double.isFinite(controls)||controls<0||controls>64)throw new IllegalArgumentException("Invalid corner radii");
        PREFS.putDouble("nodeCornerRadius",nodes);PREFS.putDouble("controlCornerRadius",controls);
        var target=PREFS.node("shortcuts");target.clear();overrides.forEach((id,list)->target.put(id,list.stream().map(k->k.keyCode()+":"+k.modifiers()).collect(java.util.stream.Collectors.joining(","))));PREFS.flush();
    }
    public static Map<String,List<com.vingame.glswing.input.GLKeyBinding>> shortcutOverrides(){
        var result=new LinkedHashMap<String,List<com.vingame.glswing.input.GLKeyBinding>>();
        try{var node=PREFS.node("shortcuts");for(String id:node.keys()){
            try{var list=new ArrayList<com.vingame.glswing.input.GLKeyBinding>();String raw=node.get(id,"");
                if(!raw.isEmpty())for(String entry:raw.split(",")){var pair=entry.split(":");if(pair.length!=2)throw new IllegalArgumentException();list.add(new com.vingame.glswing.input.GLKeyBinding(Integer.parseInt(pair[0]),Integer.parseInt(pair[1])));}
                result.put(id,List.copyOf(list));
            }catch(IllegalArgumentException invalid){java.util.logging.Logger.getLogger(ApplicationSettings.class.getName()).warning("Ignoring invalid shortcut: "+id);}
        }}catch(java.util.prefs.BackingStoreException failure){java.util.logging.Logger.getLogger(ApplicationSettings.class.getName()).warning("Cannot read shortcuts: "+failure.getMessage());}
        return Map.copyOf(result);
    }
    public static void saveAppearanceAndShortcuts(double nodes,double editors,Map<String,List<com.vingame.glswing.input.GLKeyBinding>> overrides)throws java.util.prefs.BackingStoreException{
        if(!Double.isFinite(nodes)||nodes<0||nodes>1||!Double.isFinite(editors)||editors<0||editors>1)throw new IllegalArgumentException("Invalid corner factors");
        PREFS.putDouble("nodeRounding",nodes);PREFS.putDouble("editorRounding",editors);
        var target=PREFS.node("shortcuts");target.clear();
        overrides.forEach((id,list)->target.put(id,list.stream().map(k->k.keyCode()+":"+k.modifiers()).collect(java.util.stream.Collectors.joining(","))));
        PREFS.flush();
    }
    public static void save(String language,String theme,int seconds,int days,double curvature)throws Exception{
        if(seconds<5||seconds>3600||days<1||days>365||!Double.isFinite(curvature)||curvature<0||curvature>1)throw new IllegalArgumentException("Invalid application settings");
        PREFS.putInt("autosaveSeconds",seconds);PREFS.putInt("recoveryDays",days);PREFS.putDouble("connectionCurvature",curvature);save(language,theme);
    }
    /** Legacy application preference; document settings now own feature availability. */
    @Deprecated public static boolean experimentalFeatures(){return Boolean.parseBoolean(System.getProperty("easyknack.experimental",Boolean.toString(PREFS.getBoolean("experimentalFeatures",false))));}
    @Deprecated public static void save(String language,String theme,int seconds,int days,double curvature,boolean experimental)throws Exception{
        save(language,theme,seconds,days,curvature);PREFS.putBoolean("experimentalFeatures",experimental);PREFS.flush();
    }
    public static Path documents(){
        String override=System.getProperty("easyknack.documents");
        return override!=null?Path.of(override):javax.swing.filechooser.FileSystemView.getFileSystemView().getDefaultDirectory().toPath().resolve("EasyKnack");
    }
    public static Path projects(){return documents().resolve("Projects");}
    public static Path recordings(){return documents().resolve("Recordings");}
    public static void prepareUserDirectories()throws java.io.IOException{
        Files.createDirectories(projects());Files.createDirectories(recordings());
    }
    private static Path applicationLocation(){
        try{return Path.of(ApplicationSettings.class.getProtectionDomain().getCodeSource().getLocation().toURI());}
        catch(java.net.URISyntaxException failure){throw new IllegalStateException(failure);}
    }
    public static boolean bundledExamples(){return System.getProperty("easyknack.examples")==null&&!Files.isDirectory(applicationLocation());}
    public static Path examples(){
        String override=System.getProperty("easyknack.examples");
        if(override!=null)return Path.of(override);
        return applicationLocation().getParent().resolve("Examples");
    }
}
