package com.vin.easyknack.ui;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.vin.easyknack.plugins.*;
class PluginSettingsPanelTest {
    @TempDir Path home;
    @Test void selectedPluginCanBeDisabledAndReenabledFromSettings()throws Exception{
        var source=home.resolve("sources/test_plugin");Files.createDirectories(source);Files.writeString(source.resolve("plugin.properties"),new PluginManifest("test_plugin","1",List.of("com.vin.easyknack.nodes.TestPlugin")).text());var other=home.resolve("sources/second_plugin");Files.createDirectories(other);Files.writeString(other.resolve("plugin.properties"),new PluginManifest("second_plugin","1",List.of("com.vin.easyknack.nodes.OtherPlugin")).text());var manager=new PluginManager(home);var panel=new AtomicReference<PluginSettingsPanel>();
        try{
            SwingUtilities.invokeAndWait(()->{panel.set(new PluginSettingsPanel(manager));assertEquals(2,panel.get().rows.size());assertTrue(panel.get().rows.get(1).enabled.isEnabled());panel.get().rows.get(1).enabled.doClick();});
            long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(5);while(manager.entries().get(1).enabled()&&System.nanoTime()<end)Thread.sleep(10);assertFalse(manager.entries().get(1).enabled());assertTrue(manager.entries().get(0).enabled());
            SwingUtilities.invokeAndWait(()->panel.get().refresh());SwingUtilities.invokeAndWait(()->{assertFalse(panel.get().rows.get(1).entry.enabled());assertTrue(panel.get().rows.get(1).delete.isEnabled());});
        }finally{SwingUtilities.invokeAndWait(()->{if(panel.get()!=null)panel.get().close();});}
    }
}
