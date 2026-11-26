package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.Color;
import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import com.jogamp.opengl.*;
import com.vingame.glswing.rendering.*;

@EnabledIfSystemProperty(named="easyknack.test.gl",matches="true")
class GroupTitleIconRenderingTest {
    @Test void titleSymbolsRenderAtTheirActualSizeAndUseTheProvidedColor()throws Exception{
        var profile=GLProfile.get(GLProfile.GL3);var caps=new GLCapabilities(profile);caps.setOnscreen(false);
        var drawable=GLDrawableFactory.getFactory(profile).createOffscreenAutoDrawable(null,caps,null,400,100);drawable.display();drawable.getContext().makeCurrent();
        GLRenderer2D renderer=null;
        try{
            var gl=drawable.getGL().getGL3();gl.glViewport(0,0,400,100);renderer=GLRenderer2D.create(gl);
            var frame=renderer.beginFrame(gl,400,100,Projection2D.TOP_LEFT_PIXELS.create(400,100));frame.clear(new Color(40,42,47));
            var icons=new GroupTitleIcon[]{GroupTitleIcon.FORMULA,GroupTitleIcon.INSTANCE,GroupTitleIcon.SPECTRAL,GroupTitleIcon.PARTIAL};
            for(int i=0;i<icons.length;i++){icons[i].draw(frame,25+i*100,15,32,Color.WHITE);icons[i].draw(frame,33+i*100,65,16,Color.WHITE);}
            renderer.endFrame();assertEquals(GL.GL_NO_ERROR,gl.glGetError());
            var pixels=ByteBuffer.allocateDirect(400*100*4);gl.glReadPixels(0,0,400,100,GL.GL_RGBA,GL.GL_UNSIGNED_BYTE,pixels);
            var image=new java.awt.image.BufferedImage(400,100,java.awt.image.BufferedImage.TYPE_INT_RGB);
            for(int y=0;y<100;y++)for(int x=0;x<400;x++){int n=((99-y)*400+x)*4;image.setRGB(x,y,(pixels.get(n)&255)<<16|(pixels.get(n+1)&255)<<8|(pixels.get(n+2)&255));}
            javax.imageio.ImageIO.write(image,"png",new java.io.File("target/group-type-icons.png"));
            for(int i=0;i<4;i++){int bright=0;for(int y=60;y<85;y++)for(int x=30+i*100;x<55+i*100;x++)if((image.getRGB(x,y)&255)>180)bright++;assertTrue(bright>20,icons[i]+": "+bright+" bright pixels, "+icons[i].icon().getFormat());}
        }finally{if(renderer!=null)renderer.dispose(drawable.getGL().getGL3());drawable.getContext().release();drawable.destroy();}
    }
}
