package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import static org.junit.jupiter.api.Assertions.*;

class ImpulseNoiseTest {
    @Test void nodeIsRegisteredWithDistinctAudioAndTriggerOutputs(){
        var node=NodeRegistry.require("easyknack.audio.impulsenoise");
        assertInstanceOf(ImpulseNoiseNode.class,node);
        assertEquals("independent",node.defaults().get("mode").toJavaValue());
        var rows=node.layout(new NodeState(node.defaults())).rows();
        assertEquals(PortDataType.TRIGGER,rows.stream().filter(r->r.id().equals("trigger")).findFirst().orElseThrow().dataType());
        assertEquals(2,node.processor().inputs().size());
        assertTrue(InstanceProcessorCatalog.supports("impulsenoise"));
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void nativeDensityTimingReproducibilityAndEvents()throws Exception{
        var dir=Files.createTempDirectory(Path.of("target"),"impulse-noise-").toAbsolutePath();
        RateConverterTest.compileAndRun(Path.of("native/audio-host/tests/ImpulseNoiseTest.cpp").toAbsolutePath(),dir.resolve("test.exe"),dir);
    }
}
