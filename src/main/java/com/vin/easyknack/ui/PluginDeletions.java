package com.vin.easyknack.ui;
import java.io.IOException;
import java.util.*;
import com.vin.easyknack.plugins.PluginManager;
/** Filesystem phase of Settings Save; UI confirmation and EDT definition publication are separate. */
final class PluginDeletions {
 record Result(Set<String> removed,List<PluginManager.Entry> referenced,Map<String,String> failures){}
 static Result process(PluginManager manager,Set<String> references,boolean confirmed)throws IOException{
  var removed=new LinkedHashSet<String>();var blocked=new ArrayList<PluginManager.Entry>();var failures=new LinkedHashMap<String,String>();
  for(var entry:manager.entries())if(entry.pendingDeletion()){
   if(!confirmed&&references.contains(entry.id())){blocked.add(entry);continue;}
   try{manager.remove(entry.id());removed.add(entry.id());}catch(IOException e){failures.put(entry.name(),e.getMessage());}
  }
  return new Result(Set.copyOf(removed),List.copyOf(blocked),Map.copyOf(failures));
 }
}
