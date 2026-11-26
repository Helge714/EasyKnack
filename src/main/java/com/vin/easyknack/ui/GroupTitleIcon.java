package com.vin.easyknack.ui;

import java.awt.Color;
import com.vingame.glswing.node.document.GLNodeGraphAsset;
import com.vingame.glswing.node.composite.GLCompositeGraphRegistry;
import com.vingame.glswing.rendering.*;

/** One SVG per group kind, shared by titles, creation commands and saved groups. */
enum GroupTitleIcon {
    ORDINARY(null), FORMULA("group_formula.svg"), INSTANCE("group_instance.svg"), SPECTRAL("group_spectral.svg"), PARTIAL("group_partial.svg");
    private final String resource;
    private GLIcon cached;
    GroupTitleIcon(String resource){this.resource=resource;}
    static GroupTitleIcon of(GLNodeGraphAsset asset){
        return PartialGroups.partial(asset)?PARTIAL:FormulaGroups.isFormula(asset)?FORMULA:
            SpectralGroups.spectral(asset)?SPECTRAL:MultipleGroups.multiple(asset)?INSTANCE:ORDINARY;
    }
    static GroupTitleIcon forCatalog(String type,GLCompositeGraphRegistry groups){
        if(type.equals(FormulaGroups.CREATE))return FORMULA;
        if(type.equals(MultipleGroups.CREATE_TYPE))return INSTANCE;
        if(type.equals(SpectralGroups.CREATE_TYPE))return SPECTRAL;
        if(type.equals(PartialGroups.CREATE))return PARTIAL;
        return groups.findComposite(type).flatMap(d->groups.findAsset(d.assetId())).map(GroupTitleIcon::of).orElse(null);
    }
    synchronized GLIcon icon(){
        if(this==ORDINARY)return GLBuiltinIcons.GROUP.icon();
        if(cached==null)cached=GLIcon.fromSvgResource("/easyknack/icons/"+resource,GLIcon.Format.RGBA);return cached;
    }
    void draw(GLContext2D c,float x,float y,float size,Color color){c.drawUIIcon(icon(),x,y,size,size,color);}
}
