package com.vin.easyknack.plugins;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BuildCancellationTest {
    @TempDir Path home;
    @Test void cancelledImportKeepsInstalledSourcesAndCleansStaging()throws Exception{
        var installed=home.resolve("sources/test_plugin");Files.createDirectories(installed);Files.writeString(installed.resolve("marker"),"original");
        var archive=home.resolve("test.knackplugin");try(var zip=new ZipOutputStream(Files.newOutputStream(archive))){zip.putNextEntry(new ZipEntry("plugin.properties"));zip.write(new PluginManifest("test_plugin","2",List.of("test.Plugin")).text().getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}
        var control=new PluginManager.BuildControl();var failure=new AtomicReference<Throwable>();
        var worker=new Thread(()->{try{new PluginManager(home).install(archive,phase->control.cancel(),control);}catch(Throwable e){failure.set(e);}});worker.start();worker.join(10000);
        assertFalse(worker.isAlive());assertNotNull(failure.get());assertTrue(control.isCancelled());assertEquals("original",Files.readString(installed.resolve("marker")));
        assertFalse(Files.exists(home.resolve("active.properties")));try(var files=Files.list(home.resolve("work"))){assertEquals(0,files.count());}
    }
    @Test void publicationCannotBeInterruptedByALateCancel()throws Exception{
        var control=new PluginManager.BuildControl();control.attach();control.beginCommit();assertFalse(control.cancel());assertFalse(Thread.currentThread().isInterrupted());control.detach();
    }
    @Test void cancellingCompilerTerminatesProcessTree()throws Exception{
        var marker=home.resolve("processes");var control=new PluginManager.BuildControl();var failure=new AtomicReference<Throwable>();
        String java=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
        var command=List.of(java,"-cp",System.getProperty("java.class.path"),Waiter.class.getName(),marker.toString(),"parent");
        var worker=new Thread(()->{try{control.attach();PluginManager.run(command,home,home.resolve("build.log"));}catch(Throwable e){failure.set(e);}finally{control.detach();}});
        worker.start();List<Long> pids=List.of();try{
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);while(!Files.exists(marker)&&System.nanoTime()<until)Thread.sleep(10);
            assertTrue(Files.exists(marker));pids=Files.readAllLines(marker).stream().map(Long::parseLong).toList();assertTrue(control.cancel());worker.join(10000);assertFalse(worker.isAlive());assertNotNull(failure.get());
            until=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);while(pids.stream().anyMatch(id->ProcessHandle.of(id).map(ProcessHandle::isAlive).orElse(false))&&System.nanoTime()<until)Thread.sleep(10);
            for(long id:pids)assertFalse(ProcessHandle.of(id).map(ProcessHandle::isAlive).orElse(false),"Compiler process still alive: "+id);
        }finally{control.cancel();for(long id:pids)ProcessHandle.of(id).ifPresent(ProcessHandle::destroyForcibly);worker.join(5000);}
    }
    public static class Waiter {
        public static void main(String[] args)throws Exception{
            if(args[1].equals("parent")){
                String java=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
                var child=new ProcessBuilder(java,"-cp",System.getProperty("java.class.path"),Waiter.class.getName(),args[0],"child").start();
                Files.writeString(Path.of(args[0]),ProcessHandle.current().pid()+"\n"+child.pid()+"\n");
            }
            Thread.sleep(60000);
        }
    }
}
