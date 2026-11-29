package com.vin.easyknack.nodes;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
class InstanceProcessorCatalogTest {
 @Test void everyDeclaredInstanceTypeMatchesItsJavaProcessorAndPackagedCatalog()throws Exception{
  InstanceProcessorCatalog.validate(NodeRegistry.builtinDefinitions());
  try(var input=InstanceProcessorCatalog.class.getResourceAsStream("/easyknack/InstanceProcessors.inc")){
   assertNotNull(input);assertEquals(InstanceProcessorCatalog.entries(),InstanceProcessorCatalog.parse(new String(input.readAllBytes(),StandardCharsets.UTF_8)));
  }
  assertTrue(new OscillatorNode().processor().supportsInstances());
  assertFalse(new OutputNode().processor().supportsInstances());
  assertFalse(InstanceProcessorCatalog.supports("unknown-plugin-processor"));
  assertThrows(UnsupportedOperationException.class,()->InstanceProcessorCatalog.entries().clear());
 }
 @Test void malformedDuplicateAndEmptyDeclarationsFailClosed(){
  assertThrows(IllegalArgumentException.class,()->InstanceProcessorCatalog.parse(""));
  assertThrows(IllegalArgumentException.class,()->InstanceProcessorCatalog.parse("EASYKNACK_INSTANCE_PROCESSOR(bad, Type)"));
  String line="EASYKNACK_INSTANCE_PROCESSOR(\"demo\", DemoNode)";
  assertThrows(IllegalArgumentException.class,()->InstanceProcessorCatalog.parse(line+"\n"+line));
  assertThrows(IllegalArgumentException.class,()->InstanceProcessorCatalog.parse(line+"\n#undef something"));
 }
 @Test void staleOrMismatchedCatalogCannotPassTheBuildAudit(){
  assertThrows(IllegalArgumentException.class,()->InstanceProcessorCatalog.validate(List.of()));
 }
}
