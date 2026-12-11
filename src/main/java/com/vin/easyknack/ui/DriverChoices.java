package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.Editor;
import java.util.*;

/** Choice IDs are persisted, so reordering or renaming choices does not retarget exact mappings. */
public final class DriverChoices {
    public record Choice(String id,String label) { }
    private DriverChoices() { }
    public static List<Choice> of(Editor editor){return editor instanceof Editor.ComboBox<?> combo?choices(combo):List.of();}
    private static <T> List<Choice> choices(Editor.ComboBox<T> combo){return combo.items().stream().map(item->new Choice(combo.id().apply(item),AppText.literal(item.toString()))).toList();}
}
