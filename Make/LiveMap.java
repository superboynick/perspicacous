package bell.ui;

import bell.Session;

/** Access the desktop game's own chart. The saved trail follows the player live. */
public final class LiveMap {
    private final RouteMap chart;
    public LiveMap(Canvas canvas){chart=new RouteMap(canvas);}
    public void paint(Session game,float x,float y,float width,float height) {
        chart.draw(game,null,x,y,width,height,true,true);
    }
}
