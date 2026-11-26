package com.vin.easyknack.ui;

import java.awt.Color;
import com.vingame.glswing.node.document.GLNodeGraphAsset;
import com.vingame.glswing.rendering.GLContext2D;
import com.vingame.glswing.rendering.GLStroke;

/** Application group semantics, drawn with one consistent geometric stroke. */
enum GroupTitleIcon {
    ORDINARY, FORMULA, INSTANCE, SPECTRAL, PARTIAL;
    static GroupTitleIcon of(GLNodeGraphAsset asset){
        return PartialGroups.partial(asset)?PARTIAL:FormulaGroups.isFormula(asset)?FORMULA:
            SpectralGroups.spectral(asset)?SPECTRAL:MultipleGroups.multiple(asset)?INSTANCE:ORDINARY;
    }
    void draw(GLContext2D c,float x,float y,float size,Color color){
        var previous=c.getStroke();
        try{
            c.setStroke(new GLStroke(1).withWidthSpace(GLStroke.WidthSpace.SCREEN));
            if(this==INSTANCE){
                for(int i=2;i>=0;i--)c.drawUIRoundRect(x+i*size*.2f,y+(2-i)*size*.2f,size*.6f,size*.6f,1,1,color);
                return;
            }
            c.drawUIRoundRect(x,y,size,size,1,1,color);
            switch(this){
                case FORMULA -> {
                    line(c,x,y,size,color,.67f,.23f,.53f,.23f,.44f,.32f,.44f,.7f,.35f,.78f);
                    line(c,x,y,size,color,.3f,.46f,.65f,.46f);
                }
                case SPECTRAL -> {
                    line(c,x,y,size,color,.25f,.75f,.25f,.5f);
                    line(c,x,y,size,color,.5f,.75f,.5f,.23f);
                    line(c,x,y,size,color,.75f,.75f,.75f,.38f);
                }
                case PARTIAL -> {
                    for(int i=0;i<3;i++){
                        float u=.25f+i*.25f,top=i==1?.25f:.45f;
                        line(c,x,y,size,color,u,.77f,u,top+.08f);
                        c.drawUIRoundRect(x+(u-.055f)*size,y+(top-.055f)*size,size*.11f,size*.11f,.5f,1,color);
                    }
                }
                default -> { }
            }
        }finally{c.setStroke(previous);}
    }
    private static void line(GLContext2D c,float x,float y,float size,Color color,float... points){
        for(int i=0;i<points.length;i+=2){points[i]=x+points[i]*size;points[i+1]=y+points[i+1]*size;}
        c.drawPolyline(points,color);
    }
}
