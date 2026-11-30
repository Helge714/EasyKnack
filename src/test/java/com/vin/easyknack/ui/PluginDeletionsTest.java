package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.vin.easyknack.plugins.*;
class PluginDeletionsTest {
 @TempDir Path home;
 @Test void removesUnreferencedPluginsEvenWhenReferencedDeletionIsCancelled()throws Exception{
  var m=new PluginManager(home);for(String id:List.of("used","unused")){
   var dir=m.sourcesDirectory().resolve(id);Files.createDirectories(dir);Files.writeString(dir.resolve("plugin.properties"),new PluginManifest(id,"1",List.of("com.example.Plugin")).text());m.markForDeletion(id,true);
  }
  var first=PluginDeletions.process(m,Set.of("used"),false);assertEquals(Set.of("unused"),first.removed());assertEquals("used",first.referenced().get(0).id());assertTrue(first.failures().isEmpty());
  assertEquals(List.of("used"),m.entries().stream().map(PluginManager.Entry::id).toList());assertTrue(m.entries().get(0).pendingDeletion());
  m.markForDeletion("used",false);assertTrue(PluginDeletions.process(m,Set.of("used"),false).referenced().isEmpty());assertEquals(1,m.entries().size());
  m.markForDeletion("used",true);assertEquals(Set.of("used"),PluginDeletions.process(m,Set.of("used"),true).removed());assertTrue(m.entries().isEmpty());
 }
}
