package gd.rf.kongzhongtitian.BusGame;

/**

界面语言。
*/
public enum Lang {
ZH,
EN;

public Lang toggle() {
return this == ZH ? EN : ZH;
}

public boolean isChinese() {
return this == ZH;
}
}