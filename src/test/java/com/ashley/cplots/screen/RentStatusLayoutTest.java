package com.ashley.cplots.screen;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RentStatusLayoutTest {
    @Test void everyStatusRowAndFooterFitAtSmallAndLargeGuiSizes() {
        int[][] sizes={{320,240},{426,240},{480,270},{640,360},{854,480},{1920,1080},{240,200}};
        for(var size:sizes) for(int lines:new int[]{1,2,3,5,8})
            for(boolean countdown:new boolean[]{false,true}) for(boolean teamTab:new boolean[]{false,true}) {
                var layout=RentStatusLayout.calculate(size[0],size[1],176,136,9,lines,teamTab,countdown);
                assertTrue(layout.panelX()>=0);
                assertTrue(layout.statusY()>=RentStatusLayout.EDGE_MARGIN);
                double lastRowBottom=layout.statusY()+((lines-1)*layout.lineStep()+9)*layout.textScale();
                assertTrue(lastRowBottom<=layout.panelY()-RentStatusLayout.CONTAINER_GAP+0.01,"Text enters container");
                assertTrue(layout.panelY()+136+layout.footerHeight()<=size[1]-RentStatusLayout.EDGE_MARGIN,"Footer leaves window");
                if(countdown) assertTrue(layout.loadButtonY()>=layout.panelY()+136+(teamTab?11:0)+9,"Load Plot overlaps tab");
                assertTrue(layout.textWidth()<=size[0]-16,"Text exceeds window width");
            }
    }
    @Test void ordinaryThreeRowHeaderUsesFullSizeTextAtVanillaMinimumGuiSize() {
        var layout=RentStatusLayout.calculate(320,240,176,136,9,3,false,true);
        assertEquals(1,layout.textScale());
        assertTrue(layout.lineStep()>9,"Rows need visible spacing");
    }
}
