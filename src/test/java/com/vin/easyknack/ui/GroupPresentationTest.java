package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.vingame.glswing.ui.GLComboBox;
import com.vingame.glswing.node.model.GLNodeValue;

class GroupPresentationTest {
    @Test void changingOversamplingInTheInspectorStoresANumberAndSupportsUndo()throws Exception{
        javax.swing.SwingUtilities.invokeAndWait(()->{try(var controller=new WorkspaceController()){
            var f=FormulaGroupsTest.fixture();controller.openDocument("Formula",f.document());controller.workspace().openComposite(f.asset().id());
            controller.workspace().inspectorTabs().setSelectedIndex(2);
            @SuppressWarnings("unchecked") var box=(GLComboBox<Integer>)GroupEditingTest.descendants(controller.workspace())
                .filter(c->c instanceof GLComboBox<?> combo&&combo.getItems().equals(List.of(1,2,4,8))).findFirst().orElseThrow();
            box.setSelectedItem(4);
            var changed=controller.snapshotDocument().embeddedAssets().get(f.asset().id());
            assertInstanceOf(Number.class,changed.metadata().get(FormulaGroups.OVERSAMPLING).toJavaValue());
            assertEquals(4,FormulaGroups.oversampling(changed));assertDoesNotThrow(()->FormulaGroups.materialize(changed));
            controller.history().undo();assertEquals(1,FormulaGroups.oversampling(controller.snapshotDocument().embeddedAssets().get(f.asset().id())));
            controller.history().redo();assertEquals(4,FormulaGroups.oversampling(controller.snapshotDocument().embeddedAssets().get(f.asset().id())));
        }});
    }
    @Test void documentsWithPreviouslyWrittenTextFactorsStillOpen(){
        for(String factor:List.of("1","2","4","8")){
            var original=FormulaGroups.create();var metadata=new HashMap<>(original.metadata());metadata.put(FormulaGroups.OVERSAMPLING,GLNodeValue.of(factor));
            var asset=FormulaGroups.metadata(original,metadata);assertEquals(Integer.parseInt(factor),FormulaGroups.oversampling(asset));assertDoesNotThrow(()->FormulaGroups.materialize(asset));
        }
    }
    @Test void specialGroupTypesHaveDistinctMarkers(){
        assertEquals(GroupTitleIcon.FORMULA,GroupTitleIcon.of(FormulaGroups.create()));
        assertEquals(GroupTitleIcon.INSTANCE,GroupTitleIcon.of(MultipleGroups.create()));
        assertEquals(GroupTitleIcon.SPECTRAL,GroupTitleIcon.of(SpectralGroups.create()));
        assertEquals(GroupTitleIcon.PARTIAL,GroupTitleIcon.of(PartialGroups.create()));
        assertEquals(GroupTitleIcon.ORDINARY,GroupTitleIcon.of(GroupUnitsTest.document(false).embeddedAssets().get("test.asset")));
    }
}
