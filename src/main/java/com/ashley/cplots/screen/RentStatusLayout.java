package com.ashley.cplots.screen;

/** Logical GUI coordinates: reserve the full text header and footer before centering the container. */
public record RentStatusLayout(int panelX, int panelY, int statusY, int textWidth,
                               int lineStep, float textScale, int loadButtonY, int footerHeight) {
    public static final int ROW_GAP=2, CONTAINER_GAP=6, EDGE_MARGIN=4;
    public static int textWidth(int windowWidth) { return Math.max(1,Math.min(320,windowWidth-16)); }
    public static RentStatusLayout calculate(int width,int height,int panelWidth,int panelHeight,
                                            int fontHeight,int lines,boolean teamTab,boolean loadButton) {
        int lineStep=fontHeight+ROW_GAP;
        int header=lines==0 ? 0 : lines*lineStep-ROW_GAP;
        int footer=(teamTab ? 11 : 0)+(loadButton ? 9+16 : 0);
        int gap=header==0 ? 0 : CONTAINER_GAP;
        int available=Math.max(1,height-panelHeight-footer-gap-2*EDGE_MARGIN);
        float scale=header==0 ? 1 : Math.min(1,available/(float)header);
        int drawnHeader=(int)Math.ceil(header*scale);
        int statusY=Math.max(EDGE_MARGIN,(height-drawnHeader-gap-panelHeight-footer)/2);
        int panelY=statusY+drawnHeader+gap;
        return new RentStatusLayout((width-panelWidth)/2,panelY,statusY,textWidth(width),lineStep,scale,
                panelY+panelHeight+(teamTab ? 11 : 0)+9,footer);
    }
}
