package cooking.engine;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

abstract class BookPage extends Screen {
    private static final ResourceLocation PAPER=ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"textures/gui/cookbook.png");
    static final int INK=0xFF503624, RED=0xFF962F24, GREEN=0xFF315D44;
    int left, top;

    BookPage(){super(Component.literal(SupplyGuide.local("料理手帖")));}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){left=(width-320)/2;top=(height-220)/2;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt){
        g.fill(0,0,width,height,0x6822140D);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(PAPER,left,top,0f,0f,320,220,320,220);
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        drawPages(g);
    }
    abstract void drawPages(GuiGraphics g);
    void text(GuiGraphics g,String s,int x,int y,int w,int color){
        g.drawString(font,font.plainSubstrByWidth(s,w),left+x,top+y,color,false);
    }
    Button button(int x,int y,int w,String label,Runnable click){
        return addRenderableWidget(new Button(left+x,top+y,w,15,Component.literal(label),b->click.run(),supplier->supplier.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt){
                boolean focus=isHoveredOrFocused()&&active;
                if(focus)g.fill(getX(),getY(),getX()+w,getY()+14,0x39A7642A);
                var f=BookPage.this.font;
                g.drawString(f,f.plainSubstrByWidth(getMessage().getString(),w-3),getX()+2,getY()+3,focus?RED:active?GREEN:INK,false);
            }
        });
    }
    EditBox field(int x,int y,int w,String label,String value,int limit){
        var box=addRenderableWidget(new EditBox(font,left+x,top+y,w,12,Component.literal(label)));
        box.setBordered(false);
        box.setTextColor(INK);
        box.setMaxLength(limit);
        box.setValue(value);
        return box;
    }
}
