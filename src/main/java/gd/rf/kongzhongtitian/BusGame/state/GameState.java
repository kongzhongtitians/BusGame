package gd.rf.kongzhongtitian.BusGame.state;

import gd.rf.kongzhongtitian.BusGame.Game;
import gd.rf.kongzhongtitian.BusGame.gfx.Renderer;

/**

游戏状态基类。主菜单、游戏场景等都继承它。
*/
public abstract class GameState {

protected final Game game;

protected GameState(Game game) {
this.game = game;
}

public void enter() {
}

public void update(float deltaTime) {
}

public abstract void render(Renderer renderer);

public void exit() {
}
}