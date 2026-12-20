package gd.rf.kongzhongtitian.BusGame.ui;

/**

简单的矩形按钮，只负责区域判定，绘制逻辑交给状态类。
*/
public class Button {

public final float x;
public final float y;
public final float w;
public final float h;
public final String label;

private boolean hovered;

public Button(float x, float y, float w, float h, String label) {
this.x = x;
this.y = y;
this.w = w;
this.h = h;
this.label = label;
}

public void update(float mouseX, float mouseY) {
hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
}

public boolean isHovered() {
return hovered;
}
}