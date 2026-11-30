package com.vin.easyknack.plugins;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
class PluginInventoryTest {
    @TempDir Path home;
    private PluginManager manager()throws Exception{
        var source=home.resolve("sources/test_plugin");Files.createDirectories(source.resolve("java/com/vin/easyknack/nodes"));Files.writeString(source.resolve("plugin.properties"),new PluginManifest("test_plugin","1.2",List.of("com.vin.easyknack.nodes.TestPlugin")).text());Files.writeString(source.resolve("java/com/vin/easyknack/nodes/TestPlugin.java"),"@RegisterNode(title=\"Audio Group 1\")");return new PluginManager(home);
    }
    @Test void statesSurviveRestartAndDisablingAllDoesNotCompile()throws Exception{
        var m=manager();assertEquals("Audio Group 1",m.entries().get(0).name());m.setEnabled("test_plugin",false);
        m=new PluginManager(home);assertFalse(m.entries().get(0).enabled());assertNull(m.startup(p->fail("Disabled plugins must not compile")));assertEquals(1,m.entries().size());m.setEnabled("test_plugin",true);assertTrue(new PluginManager(home).entries().get(0).enabled());
    }
    @Test void deletingSourcesPreservesCachedCodeAndRejectsTraversal()throws Exception{
        var m=manager();var cache=home.resolve("cache/loaded/code.jar");Files.createDirectories(cache.getParent());Files.writeString(cache,"loaded");
        assertThrows(java.io.IOException.class,()->m.remove("../cache"));m.remove("test_plugin");assertTrue(m.entries().isEmpty());assertFalse(Files.exists(home.resolve("sources/test_plugin")));assertEquals("loaded",Files.readString(cache));
    }
    @Test void listingDoesNotWaitForTheLongRunningBuildMonitor()throws Exception{
        var m=manager();synchronized(m){var listing=java.util.concurrent.CompletableFuture.supplyAsync(()->{try{return m.entries();}catch(Exception e){throw new java.util.concurrent.CompletionException(e);}});assertEquals(1,listing.get(5,java.util.concurrent.TimeUnit.SECONDS).size());}
    }
    @Test void emptyInstallationHasNoEntries()throws Exception{assertTrue(new PluginManager(home).entries().isEmpty());}
    @Test void deletionMarksSurviveRestartAndCanBeUndoneWithoutChangingEnabledState()throws Exception{
        var m=manager();m.markForDeletion("test_plugin",true);var reloaded=new PluginManager(home);
        assertTrue(reloaded.entries().get(0).pendingDeletion());assertTrue(reloaded.entries().get(0).enabled());
        assertTrue(Files.exists(home.resolve("sources/test_plugin/plugin.properties")));
        reloaded.markForDeletion("test_plugin",false);assertFalse(m.entries().get(0).pendingDeletion());
        reloaded.markForDeletion("test_plugin",true);reloaded.remove("test_plugin");assertTrue(m.pendingDeletions().isEmpty());
    }
    @Test void failedSettingsPreparationDoesNotPersistFlags()throws Exception{
        var m=manager();m.setEnabled("test_plugin",false);
        assertThrows(Exception.class,()->m.saveSettings(Map.of("test_plugin",true),Map.of("test_plugin",true),p->{}));
        assertFalse(m.entries().get(0).enabled());assertFalse(m.entries().get(0).pendingDeletion());
    }
}
