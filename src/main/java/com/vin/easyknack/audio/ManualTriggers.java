package com.vin.easyknack.audio;

/** Transient UI events: never model properties, undo entries or document data. */
public final class ManualTriggers {
    private ManualTriggers() { }
    private static volatile java.util.function.Consumer<String> receiver=id->{};
    private static volatile java.util.function.Consumer<String> driverReceiver;
    public static void driverReceiver(java.util.function.Consumer<String> value){driverReceiver=value;}
    private static volatile java.util.Map<String,java.util.List<String>> aliases=java.util.Map.of();
    public static void receiver(java.util.function.Consumer<String> value){receiver=value;}
    public static void aliases(java.util.Map<String,java.util.List<String>> value){aliases=java.util.Map.copyOf(value);}
    public static void fire(String id,String property){fire(id,property,receiver);}
    public static void fireDriver(String id,String property){fire(id,property,driverReceiver==null?receiver:driverReceiver);}
    private static void fire(String id,String property,java.util.function.Consumer<String> receiver){
        String owner=id,suffix="";
        while(!aliases.containsKey(owner)&&owner.contains("/")){int split=owner.lastIndexOf('/');suffix=owner.substring(split)+suffix;owner=owner.substring(0,split);}
        var targets=aliases.get(owner);
        if(targets==null)receiver.accept(id+":"+property);
        else for(String target:new java.util.LinkedHashSet<>(targets))receiver.accept(target+suffix+":"+property);
    }
}
