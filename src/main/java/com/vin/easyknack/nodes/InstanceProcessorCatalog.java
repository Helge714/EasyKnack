package com.vin.easyknack.nodes;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** Java projection of the native Instance factory table; no second supported-ID list. */
public final class InstanceProcessorCatalog {
    private static final Pattern ENTRY=Pattern.compile("EASYKNACK_INSTANCE_PROCESSOR\\(\\s*\"([a-z][a-z0-9_-]*)\"\\s*,\\s*([A-Za-z_][A-Za-z0-9_:]*)\\s*\\)");
    private static final Map<String,String> TYPES=load();
    private InstanceProcessorCatalog(){}
    public static boolean supports(String processor){return TYPES.containsKey(processor);}
    public static Optional<String> nativeType(String processor){return Optional.ofNullable(TYPES.get(processor));}
    public static Map<String,String> entries(){return TYPES;}
    static Map<String,String> parse(String text){
        var result=new TreeMap<String,String>();
        for(String line:text.split("\\R")){
            line=line.strip();if(line.isEmpty()||line.startsWith("//"))continue;
            var match=ENTRY.matcher(line);
            if(!match.matches())throw new IllegalArgumentException("Malformed Instance processor declaration: "+line);
            if(result.putIfAbsent(match.group(1),match.group(2))!=null)throw new IllegalArgumentException("Duplicate Instance processor: "+match.group(1));
        }
        if(result.isEmpty())throw new IllegalArgumentException("Empty Instance processor catalog");
        return Collections.unmodifiableMap(result);
    }
    private static Map<String,String> load(){
        try{
            var location=InstanceProcessorCatalog.class.getProtectionDomain().getCodeSource();
            if(location!=null){
                Path classes=Path.of(location.getLocation().toURI()).toAbsolutePath().normalize();
                if(Files.isDirectory(classes)&&(classes.endsWith(Path.of("target","classes"))||classes.endsWith(Path.of("target","maven-classes")))){
                    Path root=classes.getParent().getParent();
                    if(Files.isRegularFile(root.resolve("pom.xml"))&&Files.isRegularFile(root.resolve("src/main/java/com/vin/easyknack/nodes/InstanceProcessorCatalog.java")))
                        return parse(Files.readString(root.resolve("native/audio-host/src/InstanceProcessors.inc"),StandardCharsets.UTF_8));
                }
            }
            try(var input=InstanceProcessorCatalog.class.getResourceAsStream("/easyknack/InstanceProcessors.inc")){
                if(input==null)throw new IOException("Instance processor catalog missing; rebuild or reinstall EasyKnack");
                return parse(new String(input.readAllBytes(),StandardCharsets.UTF_8));
            }
        }catch(IOException|java.net.URISyntaxException failure){throw new IllegalStateException("Cannot load Instance processor capabilities",failure);}
    }
    public static void validate(Collection<BasicNode> nodes){
        var seen=new HashSet<String>();
        for(var node:nodes){
            var processor=node.processor();var type=TYPES.get(processor.id());if(type==null)continue;
            String declared=Path.of(processor.header()).getFileName().toString().replace(".hpp","");
            if(!type.equals(declared))throw new IllegalArgumentException("Instance native type mismatch: "+processor.id()+" / "+declared+" / "+type);
            seen.add(processor.id());
        }
        var missing=new TreeSet<>(TYPES.keySet());missing.removeAll(seen);
        if(!missing.isEmpty())throw new IllegalArgumentException("Instance processors without Java definitions: "+missing);
    }
}
