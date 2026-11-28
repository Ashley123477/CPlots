package com.ashley.cplots.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.*;

/** One measured, wrapped row sequence shared by the live screen and client layout validation. */
public final class RentStatusText {
    public record Line(FormattedCharSequence text,int color) {}
    private final List<Line> lines=new ArrayList<>();
    public RentStatusText(Font font,int width,String countdown,String limit,String warning) {
        append(font,width,countdown,0xFFFFFF);
        append(font,width,limit,0xFFFFFF);
        append(font,width,warning,0xFF5555);
    }
    private void append(Font font,int width,String text,int color) {
        if(text.isEmpty()) return;
        for(var line:font.split(Component.literal(text),width)) lines.add(new Line(line,color));
    }
    public List<Line> lines() { return Collections.unmodifiableList(lines); }
    public void render(GuiGraphics graphics,Font font,int screenWidth,RentStatusLayout layout) {
        graphics.pose().pushPose();
        graphics.pose().translate(screenWidth/2.0f,layout.statusY(),0);
        graphics.pose().scale(layout.textScale(),layout.textScale(),1);
        for(int i=0;i<lines.size();i++) {
            var line=lines.get(i);
            graphics.drawString(font,line.text(),-font.width(line.text())/2,i*layout.lineStep(),line.color(),true);
        }
        graphics.pose().popPose();
    }
}
