package com.vin.easyknack.ui;

import com.vin.easyknack.nodes.UnitFormat;
import com.vingame.glswing.ui.GLComboBox;
import java.util.*;

/** Shared, localized unit menus. Dimensions are navigation groups, not extra selections. */
public final class UnitChoices {
    private UnitChoices(){}
    public static void populate(GLComboBox<UnitFormat> combo,Collection<UnitFormat> units,boolean grouped){
        populate(combo,units,grouped,u->u);
    }
    public static <T> void populate(GLComboBox<T> combo,Collection<UnitFormat> units,boolean grouped,java.util.function.Function<UnitFormat,T> item){
        combo.setPopupMatchesComboWidth(false);
        combo.removeAllItems();
        var sorted=units.stream().distinct().sorted(Comparator.comparing(UnitFormat::displayName,String.CASE_INSENSITIVE_ORDER)).toList();
        if(!grouped){sorted.forEach(u->combo.addItem(item.apply(u)));return;}
        var dimensions=new TreeMap<String,List<UnitFormat>>(Comparator.comparing(d->AppText.text("unit.group."+d),String.CASE_INSENSITIVE_ORDER));
        sorted.forEach(u->dimensions.computeIfAbsent(u.dimension().toString(),k->new ArrayList<>()).add(u));
        dimensions.forEach((dimension,values)->combo.addSubMenu(AppText.text("unit.group."+dimension),values.stream().map(item).toList()));
    }
}
